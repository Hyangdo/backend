package io.github.hyangdo.ai;

/** 장소 추천 글의 제목과 소개 내용 초안을 쓰는 생성형 AI. 실패하면 AI_UNAVAILABLE 또는 AI_BAD_RESPONSE를 던진다. */
interface PlaceDraftAi {
    Draft draft(String category, String placeName, String hint);

    record Draft(String title, String content) {}
}
