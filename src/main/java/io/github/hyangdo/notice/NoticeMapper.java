package io.github.hyangdo.notice;

import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.apache.ibatis.annotations.*;

@Mapper
interface NoticeMapper {
    // 목록은 content와 updatedAt을 주지 않는다.
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Notice(long noticeId, String title, LocalDateTime createdAt, String content, LocalDateTime updatedAt) {}

    class GeneratedKey {
        public long noticeId;
    }

    @Select("""
            SELECT notice_id, title, created_at, NULL AS content, NULL AS updated_at FROM notice
            ORDER BY created_at DESC, notice_id DESC LIMIT #{size} OFFSET #{offset}
            """)
    @ConstructorArgs({
            @Arg(column = "notice_id", javaType = long.class),
            @Arg(column = "title", javaType = String.class),
            @Arg(column = "created_at", javaType = LocalDateTime.class),
            @Arg(column = "content", javaType = String.class),
            @Arg(column = "updated_at", javaType = LocalDateTime.class)})
    List<Notice> list(@Param("size") int size, @Param("offset") long offset);

    @Select("SELECT COUNT(*) FROM notice")
    long count();

    @Select("SELECT notice_id, title, created_at, content, updated_at FROM notice WHERE notice_id = #{id}")
    Notice detail(long id);

    @Select("SELECT member_id FROM member WHERE login_id = #{login} AND status = 'ACTIVE'")
    Long memberId(String login);

    @Insert("INSERT INTO notice(member_id, title, content) VALUES (#{memberId}, #{body.title}, #{body.content})")
    @Options(useGeneratedKeys = true, keyProperty = "key.noticeId", keyColumn = "notice_id")
    void insert(@Param("memberId") long memberId, @Param("body") NoticeController.Request body,
                @Param("key") GeneratedKey key);

    @Update("""
            UPDATE notice SET title=#{body.title}, content=#{body.content}, updated_at=CURRENT_TIMESTAMP
            WHERE notice_id=#{id}
            """)
    int update(@Param("id") long id, @Param("body") NoticeController.Request body);

    @Delete("DELETE FROM notice WHERE notice_id=#{id}")
    int delete(long id);
}
