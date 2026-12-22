package io.github.hyangdo.place;

import java.util.List;

import io.github.hyangdo.common.api.ApiException;
import io.github.hyangdo.common.api.ErrorCode;
import io.github.hyangdo.common.api.PageQuery;
import io.github.hyangdo.common.api.PageResponse;
import io.github.hyangdo.common.api.SidoCodes;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class PlacePostService {
    private static final List<String> CATEGORIES = List.of("ATTRACTION", "FOOD", "SPECIALTY");
    private final PlacePostMapper mapper;

    PlacePostService(PlacePostMapper mapper) {
        this.mapper = mapper;
    }

    private PlacePostMapper.Viewer viewer(String login) {
        if (login == null) return null;
        var member = mapper.viewer(login);
        if (member == null) throw new ApiException(ErrorCode.UNAUTHORIZED);
        return member;
    }

    @Transactional
    public long create(String login, PlacePostRequest request) {
        var key = new PlacePostMapper.GeneratedKey();
        mapper.insert(viewer(login).memberId(), request, key);
        return key.postId;
    }

    @Transactional(readOnly = true)
    public PageResponse<PlacePostResponse> list(String login, PageQuery page, String sidoCode, String category,
                                                String keyword, String sort, boolean mine, boolean liked) {
        var member = viewer(login);
        if ((mine || liked) && member == null) throw new ApiException(ErrorCode.UNAUTHORIZED);
        if (!List.of("latest", "score").contains(sort)) throw new ApiException(ErrorCode.INVALID_REQUEST);
        if (category != null && !CATEGORIES.contains(category)) throw new ApiException(ErrorCode.INVALID_REQUEST);
        var filter = new PlacePostMapper.Filter(mine ? member.memberId() : null,
                liked ? member.memberId() : null, SidoCodes.parse(sidoCode), category,
                keyword == null || keyword.isBlank() ? null : keyword.strip(), sort.equals("score"));
        long total = mapper.count(filter);
        if (page.offset() >= total) return PageResponse.of(List.of(), page, total);
        return PageResponse.of(mapper.list(filter, page.size(), page.offset()).stream()
                .map(PlacePostResponse::item).toList(), page, total);
    }

    private enum Action { READ, EDIT, DELETE, LIKE }

    private PlacePostMapper.Viewer authorize(long id, String login, Action action) {
        Long author = mapper.lockAuthor(id);
        var member = viewer(login);
        if (action != Action.READ && member == null) throw new ApiException(ErrorCode.UNAUTHORIZED);
        if (author == null) throw new ApiException(ErrorCode.NOT_FOUND);
        boolean owner = member != null && author == member.memberId();
        if (!owner && (action == Action.EDIT || (action == Action.DELETE && !"ADMIN".equals(member.role())))) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        return member;
    }

    private PlacePostResponse response(long id, PlacePostMapper.Viewer member) {
        return PlacePostResponse.detail(mapper.detail(id), member != null && mapper.liked(id, member.memberId()) > 0);
    }

    @Transactional
    public PlacePostResponse detail(long id, String login) {
        var member = authorize(id, login, Action.READ);
        mapper.increment(id);
        return response(id, member);
    }

    @Transactional
    public PlacePostResponse update(long id, String login, PlacePostRequest request) {
        var member = authorize(id, login, Action.EDIT);
        mapper.update(id, request);
        return response(id, member);
    }

    @Transactional
    public void delete(long id, String login) {
        authorize(id, login, Action.DELETE);
        mapper.delete(id);
    }

    @Transactional
    public PlacePostResponse.Like like(long id, String login, boolean desired) {
        long memberId = authorize(id, login, Action.LIKE).memberId();
        if (!desired) mapper.unlike(id, memberId);
        else if (mapper.liked(id, memberId) == 0) mapper.like(id, memberId);
        return new PlacePostResponse.Like(desired, mapper.likes(id));
    }
}
