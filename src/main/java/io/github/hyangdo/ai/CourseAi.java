package io.github.hyangdo.ai;

import java.util.List;

/** 후보 장소 안에서 길을 고르는 생성형 AI. 실패하면 AI_UNAVAILABLE 또는 AI_BAD_RESPONSE를 던진다. */
interface CourseAi {
    /** previous가 비어 있지 않으면 그 길을 조건에 맞게 고친다. */
    Plan recommend(List<Candidate> candidates, int days, String prompt, List<Previous> previous);

    /** AI에게 보여 줄 장소 추천 글. 이름과 좌표는 응답을 만들 때 DB 값을 다시 쓴다. */
    record Candidate(long id, String title, String category, String placeName, double lat, double lng,
                     String summary) {}

    /** 방금 받은 추천의 장소. 다시 추천받을 때 보낸다. */
    record Previous(int dayNo, String placeName) {}

    /** AI가 고른 결과. id는 후보의 식별자다. title과 hashtags는 제안이라 없을 수 있다. */
    record Plan(String comment, String title, List<String> hashtags, List<Pick> items) {}

    /** visitTime(HH:mm)과 stayMinutes(분)는 제안이라 없거나 형식이 틀릴 수 있다. */
    record Pick(long id, int dayNo, int visitOrder, String reason, String visitTime, Integer stayMinutes) {
        Pick(long id, int dayNo, int visitOrder, String reason) {
            this(id, dayNo, visitOrder, reason, null, null);
        }
    }
}
