package io.github.hyangdo.free;

import java.util.List;

import io.github.hyangdo.common.api.ApiException;
import io.github.hyangdo.common.api.ErrorCode;
import io.github.hyangdo.common.api.PageQuery;
import io.github.hyangdo.common.api.PageResponse;
import io.github.hyangdo.common.api.SidoCodes;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class FreePostService {
    private final FreePostMapper mapper;

    FreePostService(FreePostMapper mapper) {
        this.mapper = mapper;
    }

    private FreePostMapper.Viewer viewer(String login) {
        if (login == null) return null;
        var member = mapper.viewer(login);
        if (member == null) throw new ApiException(ErrorCode.UNAUTHORIZED);
        return member;
    }

    @Transactional
    public long create(String login, FreePostRequest request) {
        var key = new FreePostMapper.GeneratedKey();
        mapper.insert(viewer(login).memberId(), request, key);
        return key.freePostId;
    }

    @Transactional(readOnly = true)
    public PageResponse<FreePostResponse> list(String login, PageQuery page, String sidoCode, String keyword,
                                               boolean mine) {
        var member = viewer(login);
        if (mine && member == null) throw new ApiException(ErrorCode.UNAUTHORIZED);
        var filter = new FreePostMapper.Filter(mine ? member.memberId() : null, SidoCodes.parse(sidoCode),
                keyword == null || keyword.isBlank() ? null : keyword.strip());
        long total = mapper.count(filter);
        if (page.offset() >= total) return PageResponse.of(List.of(), page, total);
        return PageResponse.of(mapper.list(filter, page.size(), page.offset()).stream()
                .map(FreePostResponse::item).toList(), page, total);
    }

    @Transactional(readOnly = true)
    public FreePostResponse detail(long id) {
        var row = mapper.detail(id);
        if (row == null) throw new ApiException(ErrorCode.NOT_FOUND);
        return FreePostResponse.detail(row);
    }

    // 수정은 작성자만, 삭제는 작성자 또는 운영자만 할 수 있다.
    private void authorize(long id, String login, boolean delete) {
        var member = viewer(login);
        Long author = mapper.lockAuthor(id);
        if (author == null) throw new ApiException(ErrorCode.NOT_FOUND);
        boolean owner = author == member.memberId();
        if (!owner && !(delete && "ADMIN".equals(member.role()))) throw new ApiException(ErrorCode.FORBIDDEN);
    }

    @Transactional
    public FreePostResponse update(long id, String login, FreePostRequest request) {
        authorize(id, login, false);
        mapper.update(id, request);
        return FreePostResponse.detail(mapper.detail(id));
    }

    @Transactional
    public void delete(long id, String login) {
        authorize(id, login, true);
        mapper.delete(id);
    }
}
