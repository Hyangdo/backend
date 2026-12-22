package io.github.hyangdo.course;

import java.util.List;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;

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

    record Row(long courseId, String title, String sidoCode, String hashtags, String visibility,
               int viewCount, long likeCount, long memberId, String nickname,
               LocalDateTime createdAt, LocalDateTime updatedAt) {}
    /** imageUrl은 좌표가 같은 장소 추천 글의 대표 사진이다. 그런 글이 없으면 null. */
    record Place(long courseId, int dayNo, int visitOrder, String placeName, BigDecimal lat,
                 BigDecimal lng, LocalTime visitTime, Integer stayMinutes, String memo, String imageUrl) {
        CourseResponse.Item item() {
            return new CourseResponse.Item(dayNo, visitOrder, placeName, lat, lng,
                    visitTime == null ? null : visitTime.toString(), stayMinutes, memo, imageUrl);
        }
    }
    /** liker가 있으면 그 회원이 좋아요한 길만, placePostId가 있으면 그 글의 장소가 든 길만 */
    record Filter(Long owner, Long liker, Long placePostId, List<String> sidoCodes, String keyword,
                  boolean score) {}
    record Access(long memberId, String visibility) {}
    record Viewer(long memberId, String role) {}

    List<Row> list(@Param("filter") Filter filter, @Param("size") int size, @Param("offset") long offset);
    long count(@Param("filter") Filter filter);
    Row detail(long id);
    List<Place> places(@Param("ids") List<Long> ids);

    @Select("SELECT member_id, role FROM member WHERE login_id = #{login} AND status = 'ACTIVE'")
    Viewer viewer(String login);

    @Select("SELECT member_id, visibility FROM course WHERE course_id = #{id} FOR UPDATE")
    Access lock(long id);

    @Update("UPDATE course SET view_count = view_count + 1, updated_at = updated_at WHERE course_id = #{id}")
    void increment(long id);

    @Update("""
            UPDATE course SET title=#{body.title}, sido_code=#{body.sidoCode}, hashtags=#{tags},
                   visibility=#{body.visibility}, updated_at=CURRENT_TIMESTAMP WHERE course_id=#{id}
            """)
    void update(@Param("id") long id, @Param("body") CourseRequest body, @Param("tags") String tags);

    @Delete("DELETE FROM course_item WHERE course_id=#{id}")
    void clearPlaces(long id);

    @Delete("DELETE FROM course WHERE course_id=#{id}")
    void delete(long id);

    @Select("SELECT COUNT(*) FROM course_like WHERE course_id=#{id}")
    long likes(long id);

    @Select("SELECT COUNT(*) FROM course_like WHERE course_id=#{id} AND member_id=#{member}")
    int liked(@Param("id") long id, @Param("member") long member);

    @Insert("INSERT INTO course_like(course_id,member_id) VALUES(#{id},#{member})")
    void like(@Param("id") long id, @Param("member") long member);

    @Delete("DELETE FROM course_like WHERE course_id=#{id} AND member_id=#{member}")
    void unlike(@Param("id") long id, @Param("member") long member);
}
