package io.github.hyangdo.course;

import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

import io.github.hyangdo.common.api.ApiError;
import io.github.hyangdo.common.api.ApiException;
import io.github.hyangdo.common.api.ErrorCode;
import io.github.hyangdo.common.api.PageQuery;
import io.github.hyangdo.common.api.PageResponse;
import io.github.hyangdo.common.api.SidoCodes;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class CourseService {
    private final CourseMapper mapper;

    CourseService(CourseMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional
    public long create(String loginId, CourseRequest request) {
        String tags = validateAndJoinTags(request);
        Long memberId = mapper.activeMemberId(loginId);
        if (memberId == null) throw new ApiException(ErrorCode.UNAUTHORIZED);
        var key = new CourseMapper.GeneratedKey();
        mapper.insertCourse(memberId, request, tags, key);
        mapper.insertItems(key.courseId, request.items());
        return key.courseId;
    }

    private record Position(int day, int order) {}

    private String validateAndJoinTags(CourseRequest request) {
        var positions = new HashSet<Position>();
        for (int i = 0; i < request.items().size(); i++) {
            var item = request.items().get(i);
            if (!positions.add(new Position(item.dayNo(), item.visitOrder()))) {
                throw new ApiException(ErrorCode.VALIDATION_FAILED, List.of(
                        new ApiError.FieldError("items[" + i + "].visitOrder", "같은 일차에 중복된 방문 순서입니다.")));
            }
        }

        return request.hashtags() == null || request.hashtags().isEmpty()
                ? null : String.join(" ", request.hashtags());
    }

    private CourseMapper.Viewer viewer(String login) {
        if (login == null) return null;
        var member = mapper.viewer(login);
        if (member == null) throw new ApiException(ErrorCode.UNAUTHORIZED);
        return member;
    }

    @Transactional(readOnly = true)
    public PageResponse<CourseResponse> list(String login, PageQuery page, String sidoCode,
                                              String keyword, String sort, boolean mine, boolean liked,
                                              Long placePostId) {
        var member = viewer(login);
        if ((mine || liked) && member == null) throw new ApiException(ErrorCode.UNAUTHORIZED);
        if (!List.of("latest", "score").contains(sort)) throw new ApiException(ErrorCode.INVALID_REQUEST);
        var filter = new CourseMapper.Filter(mine ? member.memberId() : null,
                liked ? member.memberId() : null, placePostId, SidoCodes.parse(sidoCode),
                keyword == null || keyword.isBlank() ? null : keyword.strip(), sort.equals("score"));
        long total = mapper.count(filter);
        if (page.offset() >= total) return PageResponse.of(List.of(), page, total);
        var rows = mapper.list(filter, page.size(), page.offset());
        var grouped = mapper.places(rows.stream().map(CourseMapper.Row::courseId).toList()).stream()
                .collect(Collectors.groupingBy(CourseMapper.Place::courseId,
                        Collectors.mapping(CourseMapper.Place::item, Collectors.toList())));
        return PageResponse.of(rows.stream().map(row -> CourseResponse.of(row,
                grouped.getOrDefault(row.courseId(), List.of()), null)).toList(), page, total);
    }

    private enum Action { READ, EDIT, DELETE, LIKE }

    // 같은 길의 공개 범위 변경, 조회수 증가와 좋아요 처리를 직렬화한다.
    private CourseMapper.Viewer authorize(long id, String login, Action action) {
        var access = mapper.lock(id);
        var member = viewer(login);
        if (action != Action.READ && member == null) throw new ApiException(ErrorCode.UNAUTHORIZED);
        if (access == null) throw new ApiException(ErrorCode.NOT_FOUND);
        boolean owner = member != null && access.memberId() == member.memberId();
        if (!owner && "PRIVATE".equals(access.visibility())) throw new ApiException(ErrorCode.NOT_FOUND);
        if (!owner && (action == Action.EDIT || (action == Action.DELETE && !"ADMIN".equals(member.role())))) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        return member;
    }

    private CourseResponse response(long id, CourseMapper.Viewer member) {
        var items = mapper.places(List.of(id)).stream().map(CourseMapper.Place::item).toList();
        return CourseResponse.of(mapper.detail(id), items,
                member != null && mapper.liked(id, member.memberId()) > 0);
    }

    @Transactional
    public CourseResponse detail(long id, String login) {
        var member = authorize(id, login, Action.READ);
        mapper.increment(id);
        return response(id, member);
    }

    @Transactional
    public CourseResponse update(long id, String login, CourseRequest request) {
        var member = authorize(id, login, Action.EDIT);
        mapper.update(id, request, validateAndJoinTags(request));
        mapper.clearPlaces(id);
        mapper.insertItems(id, request.items());
        return response(id, member);
    }

    @Transactional
    public void delete(long id, String login) {
        authorize(id, login, Action.DELETE);
        mapper.delete(id);
    }

    @Transactional
    public CourseResponse.Like like(long id, String login, boolean desired) {
        var member = authorize(id, login, Action.LIKE);
        long memberId = member.memberId();
        if (!desired) mapper.unlike(id, memberId);
        else if (mapper.liked(id, memberId) == 0) mapper.like(id, memberId);
        return new CourseResponse.Like(desired, mapper.likes(id));
    }
}
