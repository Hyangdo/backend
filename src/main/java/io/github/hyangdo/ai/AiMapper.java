package io.github.hyangdo.ai;

import java.math.BigDecimal;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
interface AiMapper {
    record Place(long postId, String title, String category, String placeName, BigDecimal lat, BigDecimal lng,
                 String content) {}

    // 랭킹과 같은 점수(조회수 + 좋아요 × 5) 순으로 후보를 고른다.
    @Select("""
            SELECT p.post_id, p.title, p.category, p.place_name, p.lat, p.lng, p.content
            FROM place_post p
            LEFT JOIN (SELECT post_id, COUNT(*) AS likes FROM place_post_like GROUP BY post_id) l
                ON l.post_id = p.post_id
            WHERE p.sido_code = #{sidoCode}
            ORDER BY p.view_count + COALESCE(l.likes, 0) * 5 DESC, p.created_at DESC, p.post_id DESC
            LIMIT #{limit}
            """)
    List<Place> candidates(@Param("sidoCode") String sidoCode, @Param("limit") int limit);
}
