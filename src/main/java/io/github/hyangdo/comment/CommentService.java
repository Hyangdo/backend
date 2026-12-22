package io.github.hyangdo.comment;

import java.util.List;

import io.github.hyangdo.common.api.ApiException;
import io.github.hyangdo.common.api.ErrorCode;
import io.github.hyangdo.common.api.PageQuery;
import io.github.hyangdo.common.api.PageResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class CommentService {
    enum Target { COURSE, PLACE_POST }

    private final CommentMapper mapper;

    CommentService(CommentMapper mapper) {
        this.mapper = mapper;
    }

    private CommentMapper.Viewer viewer(String login) {
        if (login == null) return null;
        var member = mapper.viewer(login);
        if (member == null) throw new ApiException(ErrorCode.UNAUTHORIZED);
        return member;
    }

    /** 후기를 달 대상이 있고 볼 수 있는지 확인한다. 나만 보기인 남의 길은 없는 것으로 본다. */
    private void requireVisible(Target target, long id, CommentMapper.Viewer member) {
        if (target == Target.PLACE_POST) {
            if (mapper.post(id) == 0) throw new ApiException(ErrorCode.NOT_FOUND);
            return;
        }
        var course = mapper.course(id);
        boolean owner = course != null && member != null && course.memberId() == member.memberId();
        if (course == null || ("PRIVATE".equals(course.visibility()) && !owner)) {
            throw new ApiException(ErrorCode.NOT_FOUND);
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<CommentController.Item> list(Target target, long id, String login, PageQuery page) {
        requireVisible(target, id, viewer(login));
        boolean course = target == Target.COURSE;
        long total = course ? mapper.countByCourse(id) : mapper.countByPost(id);
        if (page.offset() >= total) return PageResponse.of(List.of(), page, total);
        var rows = course ? mapper.listByCourse(id, page.size(), page.offset())
                : mapper.listByPost(id, page.size(), page.offset());
        return PageResponse.of(rows.stream().map(CommentController.Item::of).toList(), page, total);
    }

    @Transactional
    public long create(Target target, long id, String login, String content) {
        var member = viewer(login);
        requireVisible(target, id, member);
        var key = new CommentMapper.GeneratedKey();
        boolean course = target == Target.COURSE;
        mapper.insert(member.memberId(), course ? id : null, course ? null : id, content.strip(), key);
        return key.commentId;
    }

    @Transactional
    public void delete(long commentId, String login) {
        var member = viewer(login);
        Long author = mapper.author(commentId);
        if (author == null) throw new ApiException(ErrorCode.NOT_FOUND);
        if (author != member.memberId() && !"ADMIN".equals(member.role())) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        mapper.delete(commentId);
    }
}
