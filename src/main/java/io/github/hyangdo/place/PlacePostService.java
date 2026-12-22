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
    private final PlacePhotoFinder photos;

    PlacePostService(PlacePostMapper mapper, PlacePhotoFinder photos) {
        this.mapper = mapper;
        this.photos = photos;
    }

    private PlacePostMapper.Viewer viewer(String login) {
        if (login == null) return null;
        var member = mapper.viewer(login);
        if (member == null) throw new ApiException(ErrorCode.UNAUTHORIZED);
        return member;
    }

    @Transactional
    public long create(String login, PlacePostRequest request) {
        var member = viewer(login);
        // 대표 사진은 저장할 때 한 번만 찾는다. 못 찾아도 글은 저장한다.
        String imageUrl = photos.find(request.placeName(), request.lat(), request.lng());
        var key = new PlacePostMapper.GeneratedKey();
        mapper.insert(member.memberId(), request, imageUrl, key);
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
        // 장소가 그대로면 사진도 그대로 둔다. 바깥 API는 글을 잠그기 전에 부른다.
        var before = mapper.detail(id);
        boolean samePlace = before != null && before.placeName().equals(request.placeName())
                && before.lat().compareTo(request.lat()) == 0 && before.lng().compareTo(request.lng()) == 0;
        String imageUrl = before == null ? null
                : samePlace ? before.imageUrl() : photos.find(request.placeName(), request.lat(), request.lng());
        var member = authorize(id, login, Action.EDIT);
        mapper.update(id, request, imageUrl);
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
