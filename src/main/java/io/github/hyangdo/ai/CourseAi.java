package io.github.hyangdo.ai;

import java.util.List;

/** 후보 장소 안에서 길을 고르는 생성형 AI. 실패하면 AI_UNAVAILABLE 또는 AI_BAD_RESPONSE를 던진다. */
interface CourseAi {
    Plan recommend(List<Candidate> candidates, int days, String prompt);

    /** AI에게 보여 줄 장소 추천 글. 이름과 좌표는 응답을 만들 때 DB 값을 다시 쓴다. */
    record Candidate(long id, String title, String category, String placeName, double lat, double lng,
                     String summary) {}

    /** AI가 고른 결과. id는 후보의 식별자다. */
    record Plan(String comment, List<Pick> items) {}

    record Pick(long id, int dayNo, int visitOrder, String reason) {}
}
