package io.github.hyangdo.member;

import org.apache.ibatis.annotations.*;

@Mapper
interface MemberMapper {
    record Account(long memberId, String loginId, String passwordHash, String nickname, String role, String status) {}

    class GeneratedKey {
        public long memberId;
    }

    // 탈퇴한 회원의 아이디도 다시 쓸 수 없다.
    @Select("SELECT COUNT(*) FROM member WHERE login_id = #{loginId}")
    int countLoginId(String loginId);

    @Insert("""
            INSERT INTO member(login_id, password_hash, nickname)
            VALUES (#{request.loginId}, #{passwordHash}, #{request.nickname})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "key.memberId", keyColumn = "member_id")
    void insert(@Param("request") MemberRequest.Signup request, @Param("passwordHash") String passwordHash,
                @Param("key") GeneratedKey key);

    @Select("""
            SELECT member_id, login_id, password_hash, nickname, role, status
            FROM member WHERE login_id = #{loginId}
            """)
    Account find(String loginId);

    // 수정과 탈퇴가 겹치지 않도록 활동 회원 행을 잠근다.
    @Select("""
            SELECT member_id, login_id, password_hash, nickname, role, status
            FROM member WHERE login_id = #{loginId} AND status = 'ACTIVE' FOR UPDATE
            """)
    Account lockActive(String loginId);

    @Select("""
            SELECT member_id, login_id, nickname, role, created_at
            FROM member WHERE login_id = #{loginId} AND status = 'ACTIVE'
            """)
    MemberResponse me(String loginId);

    @Update("""
            UPDATE member SET nickname = COALESCE(#{nickname}, nickname),
                   password_hash = COALESCE(#{passwordHash}, password_hash)
            WHERE member_id = #{memberId}
            """)
    void update(@Param("memberId") long memberId, @Param("nickname") String nickname,
                @Param("passwordHash") String passwordHash);

    @Update("UPDATE member SET status = 'WITHDRAWN', withdrawn_at = CURRENT_TIMESTAMP WHERE member_id = #{memberId}")
    void withdraw(long memberId);
}
