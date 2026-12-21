package io.github.hyangdo.course;

import java.util.HashSet;
import java.util.List;

import io.github.hyangdo.common.api.ApiError;
import io.github.hyangdo.common.api.ApiException;
import io.github.hyangdo.common.api.ErrorCode;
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
        var positions = new HashSet<Position>();
        for (int i = 0; i < request.items().size(); i++) {
            var item = request.items().get(i);
            if (!positions.add(new Position(item.dayNo(), item.visitOrder()))) {
                throw new ApiException(ErrorCode.VALIDATION_FAILED, List.of(
                        new ApiError.FieldError("items[" + i + "].visitOrder", "같은 일차에 중복된 방문 순서입니다.")));
            }
        }

        Long memberId = mapper.activeMemberId(loginId);
        if (memberId == null) throw new ApiException(ErrorCode.UNAUTHORIZED);
        var key = new CourseMapper.GeneratedKey();
        String tags = request.hashtags() == null || request.hashtags().isEmpty()
                ? null : String.join(" ", request.hashtags());
        mapper.insertCourse(memberId, request, tags, key);
        mapper.insertItems(key.courseId, request.items());
        return key.courseId;
    }

    private record Position(int day, int order) {}
}
