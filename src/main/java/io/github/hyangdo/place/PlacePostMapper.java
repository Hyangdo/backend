package io.github.hyangdo.place;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.*;

@Mapper
interface PlacePostMapper {
    record Row(long postId, String title, String category, String sidoCode, String content, String placeName,
               BigDecimal lat, BigDecimal lng, String imageUrl, int viewCount, long likeCount, long memberId, String nickname,
               LocalDateTime createdAt, LocalDateTime updatedAt) {}
    /** liker가 있으면 그 회원이 좋아요한 글만 */
    record Filter(Long owner, Long liker, List<String> sidoCodes, String category, String keyword,
                  boolean score) {}
    record Viewer(long memberId, String role) {}

    class GeneratedKey {
        public long postId;
    }

    List<Row> list(@Param("filter") Filter filter, @Param("size") int size, @Param("offset") long offset);
    long count(@Param("filter") Filter filter);
    Row detail(long id);

    @Select("SELECT member_id, role FROM member WHERE login_id = #{login} AND status = 'ACTIVE'")
    Viewer viewer(String login);

    @Insert("""
            INSERT INTO place_post(member_id, sido_code, category, title, content, place_name, lat, lng, image_url)
            VALUES (#{memberId}, #{body.sidoCode}, #{body.category}, #{body.title}, #{body.content},
                    #{body.placeName}, #{body.lat}, #{body.lng}, #{imageUrl})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "key.postId", keyColumn = "post_id")
    void insert(@Param("memberId") long memberId, @Param("body") PlacePostRequest body,
                @Param("imageUrl") String imageUrl, @Param("key") GeneratedKey key);

    // 같은 글의 조회수 증가와 좋아요 처리를 직렬화한다.
    @Select("SELECT member_id FROM place_post WHERE post_id = #{id} FOR UPDATE")
    Long lockAuthor(long id);

    @Update("UPDATE place_post SET view_count = view_count + 1, updated_at = updated_at WHERE post_id = #{id}")
    void increment(long id);

    @Update("""
            UPDATE place_post SET sido_code=#{body.sidoCode}, category=#{body.category}, title=#{body.title},
                   content=#{body.content}, place_name=#{body.placeName}, lat=#{body.lat}, lng=#{body.lng},
                   image_url=#{imageUrl}, updated_at=CURRENT_TIMESTAMP
            WHERE post_id=#{id}
            """)
    void update(@Param("id") long id, @Param("body") PlacePostRequest body, @Param("imageUrl") String imageUrl);

    // 좋아요는 외래 키의 ON DELETE CASCADE로 함께 지워진다.
    @Delete("DELETE FROM place_post WHERE post_id=#{id}")
    void delete(long id);

    @Select("SELECT COUNT(*) FROM place_post_like WHERE post_id=#{id}")
    long likes(long id);

    @Select("SELECT COUNT(*) FROM place_post_like WHERE post_id=#{id} AND member_id=#{member}")
    int liked(@Param("id") long id, @Param("member") long member);

    @Insert("INSERT INTO place_post_like(post_id, member_id) VALUES(#{id}, #{member})")
    void like(@Param("id") long id, @Param("member") long member);

    @Delete("DELETE FROM place_post_like WHERE post_id=#{id} AND member_id=#{member}")
    void unlike(@Param("id") long id, @Param("member") long member);
}
