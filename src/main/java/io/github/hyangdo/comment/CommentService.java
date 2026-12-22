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
    enum Target { COURSE, PLACE_POST, FREE_POST }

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

    /** 후기나 댓글을 달 대상이 있고 볼 수 있는지 확인한다. 나만 보기인 남의 길은 없는 것으로 본다. */
    private void requireVisible(Target target, long id, CommentMapper.Viewer member) {
        if (target != Target.COURSE) {
            int found = target == Target.PLACE_POST ? mapper.post(id) : mapper.freePost(id);
            if (found == 0) throw new ApiException(ErrorCode.NOT_FOUND);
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
        long total = switch (target) {
            case COURSE -> mapper.countByCourse(id);
            case PLACE_POST -> mapper.countByPost(id);
            case FREE_POST -> mapper.countByFreePost(id);
        };
        if (page.offset() >= total) return PageResponse.of(List.of(), page, total);
        var rows = switch (target) {
            case COURSE -> mapper.listByCourse(id, page.size(), page.offset());
            case PLACE_POST -> mapper.listByPost(id, page.size(), page.offset());
            case FREE_POST -> mapper.listByFreePost(id, page.size(), page.offset());
        };
        return PageResponse.of(rows.stream().map(CommentController.Item::of).toList(), page, total);
    }

    @Transactional
    public long create(Target target, long id, String login, String content) {
        var member = viewer(login);
        requireVisible(target, id, member);
        var key = new CommentMapper.GeneratedKey();
        mapper.insert(member.memberId(), target == Target.COURSE ? id : null,
                target == Target.PLACE_POST ? id : null, target == Target.FREE_POST ? id : null, content.strip(), key);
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
