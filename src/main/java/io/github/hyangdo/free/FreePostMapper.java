package io.github.hyangdo.free;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.*;

@Mapper
interface FreePostMapper {
    record Row(long freePostId, String title, String sidoCode, String content, long memberId, String nickname,
               LocalDateTime createdAt, LocalDateTime updatedAt) {}
    record Filter(Long owner, List<String> sidoCodes, String keyword) {}
    record Viewer(long memberId, String role) {}

    class GeneratedKey {
        public long freePostId;
    }

    List<Row> list(@Param("filter") Filter filter, @Param("size") int size, @Param("offset") long offset);
    long count(@Param("filter") Filter filter);
    Row detail(long id);

    @Select("SELECT member_id, role FROM member WHERE login_id = #{login} AND status = 'ACTIVE'")
    Viewer viewer(String login);

    @Select("SELECT member_id FROM free_post WHERE free_post_id = #{id} FOR UPDATE")
    Long lockAuthor(long id);

    @Insert("""
            INSERT INTO free_post(member_id, sido_code, title, content)
            VALUES (#{memberId}, #{body.sidoCode}, #{body.title}, #{body.content})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "key.freePostId", keyColumn = "free_post_id")
    void insert(@Param("memberId") long memberId, @Param("body") FreePostRequest body,
                @Param("key") GeneratedKey key);

    @Update("""
            UPDATE free_post SET sido_code=#{body.sidoCode}, title=#{body.title}, content=#{body.content},
                   updated_at=CURRENT_TIMESTAMP
            WHERE free_post_id=#{id}
            """)
    void update(@Param("id") long id, @Param("body") FreePostRequest body);

    @Delete("DELETE FROM free_post WHERE free_post_id=#{id}")
    void delete(long id);
}
