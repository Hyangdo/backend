package io.github.hyangdo.comment;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.*;

@Mapper
interface CommentMapper {
    record Row(long commentId, String content, long memberId, String nickname, LocalDateTime createdAt) {}
    record Viewer(long memberId, String role) {}
    record CourseAccess(long memberId, String visibility) {}

    class GeneratedKey {
        public long commentId;
    }

    String ROW = """
            SELECT c.comment_id, c.content, c.member_id,
                   CASE WHEN m.status = 'WITHDRAWN' THEN '탈퇴한 회원' ELSE m.nickname END AS nickname,
                   c.created_at
            FROM comment c JOIN member m ON c.member_id = m.member_id
            """;
    String ORDER = " ORDER BY c.created_at DESC, c.comment_id DESC LIMIT #{size} OFFSET #{offset}";

    @Select("SELECT member_id, role FROM member WHERE login_id = #{login} AND status = 'ACTIVE'")
    Viewer viewer(String login);

    @Select("SELECT member_id, visibility FROM course WHERE course_id = #{id}")
    CourseAccess course(long id);

    @Select("SELECT COUNT(*) FROM place_post WHERE post_id = #{id}")
    int post(long id);

    @Select("SELECT COUNT(*) FROM free_post WHERE free_post_id = #{id}")
    int freePost(long id);

    @Select(ROW + " WHERE c.course_id = #{id}" + ORDER)
    List<Row> listByCourse(@Param("id") long id, @Param("size") int size, @Param("offset") long offset);

    @Select("SELECT COUNT(*) FROM comment WHERE course_id = #{id}")
    long countByCourse(long id);

    @Select(ROW + " WHERE c.post_id = #{id}" + ORDER)
    List<Row> listByPost(@Param("id") long id, @Param("size") int size, @Param("offset") long offset);

    @Select("SELECT COUNT(*) FROM comment WHERE post_id = #{id}")
    long countByPost(long id);

    @Select(ROW + " WHERE c.free_post_id = #{id}" + ORDER)
    List<Row> listByFreePost(@Param("id") long id, @Param("size") int size, @Param("offset") long offset);

    @Select("SELECT COUNT(*) FROM comment WHERE free_post_id = #{id}")
    long countByFreePost(long id);

    // courseId, postId, freePostId 중 하나만 넘긴다.
    @Insert("""
            INSERT INTO comment(member_id, course_id, post_id, free_post_id, content)
            VALUES (#{memberId}, #{courseId}, #{postId}, #{freePostId}, #{content})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "key.commentId", keyColumn = "comment_id")
    void insert(@Param("memberId") long memberId, @Param("courseId") Long courseId, @Param("postId") Long postId,
                @Param("freePostId") Long freePostId, @Param("content") String content,
                @Param("key") GeneratedKey key);

    @Select("SELECT member_id FROM comment WHERE comment_id = #{id}")
    Long author(long id);

    @Delete("DELETE FROM comment WHERE comment_id = #{id}")
    void delete(long id);
}
