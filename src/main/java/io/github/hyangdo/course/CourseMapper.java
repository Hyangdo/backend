package io.github.hyangdo.course;

import java.util.List;

import org.apache.ibatis.annotations.*;

@Mapper
interface CourseMapper {
    @Select("SELECT member_id FROM member WHERE login_id = #{loginId} AND status = 'ACTIVE' FOR UPDATE")
    Long activeMemberId(String loginId);

    @Insert("""
            INSERT INTO course(member_id, title, sido_code, hashtags, visibility)
            VALUES (#{memberId}, #{request.title}, #{request.sidoCode}, #{tags}, #{request.visibility})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "key.courseId")
    void insertCourse(@Param("memberId") long memberId, @Param("request") CourseRequest request,
                      @Param("tags") String tags, @Param("key") GeneratedKey key);

    class GeneratedKey {
        public long courseId;
    }

    @Insert("""
            <script>
            INSERT INTO course_item(course_id, day_no, visit_order, place_name, lat, lng, visit_time, stay_minutes, memo)
            VALUES
            <foreach collection="items" item="p" separator=",">
                (#{courseId}, #{p.dayNo}, #{p.visitOrder}, #{p.placeName}, #{p.lat}, #{p.lng},
                 #{p.visitTime}, #{p.stayMinutes}, #{p.memo})
            </foreach>
            </script>
            """)
    void insertItems(@Param("courseId") long courseId, @Param("items") List<CourseRequest.Item> items);
}
