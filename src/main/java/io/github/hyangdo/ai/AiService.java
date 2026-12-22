package io.github.hyangdo.ai;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import io.github.hyangdo.common.api.ApiException;
import io.github.hyangdo.common.api.ErrorCode;
import org.springframework.stereotype.Service;

@Service
class AiService {
    static final int MAX_CANDIDATES = 50;
    static final int MAX_PLACES = 30;
    private static final int SUMMARY_LENGTH = 100;
    private static final int MEMO_LENGTH = 500;
    private static final int TITLE_LENGTH = 100;
    private static final int MAX_HASHTAGS = 5;
    private static final int HASHTAG_LENGTH = 20;
    private static final int MAX_STAY_MINUTES = 600;
    private static final int DRAFT_LENGTH = 1000;

    private final AiMapper mapper;
    private final CourseAi ai;
    private final PlaceDraftAi draftAi;

    AiService(AiMapper mapper, CourseAi ai, PlaceDraftAi draftAi) {
        this.mapper = mapper;
        this.ai = ai;
        this.draftAi = draftAi;
    }

    /** 장소 추천 글의 초안. 제목이나 내용이 비어 있으면 쓸 수 없는 응답으로 본다. */
    AiController.DraftResponse draft(AiController.DraftRequest request) {
        var draft = draftAi.draft(request.category(), request.placeName().strip(), request.hint().strip());
        String title = draft == null ? null : blankToNull(cut(draft.title(), TITLE_LENGTH));
        String content = draft == null ? null : blankToNull(cut(draft.content(), DRAFT_LENGTH));
        if (title == null || content == null) throw new ApiException(ErrorCode.AI_BAD_RESPONSE);
        return new AiController.DraftResponse(title, content);
    }

    AiController.Response recommend(AiController.Request request) {
        int days = request.days() == null ? 1 : request.days();
        var places = mapper.candidates(request.sidoCode(), MAX_CANDIDATES);
        if (places.isEmpty()) throw new ApiException(ErrorCode.AI_NO_CANDIDATES);

        var candidates = places.stream().map(p -> new CourseAi.Candidate(p.postId(), p.title(), p.category(),
                p.placeName(), p.lat().doubleValue(), p.lng().doubleValue(),
                cut(p.content(), SUMMARY_LENGTH))).toList();
        var previous = request.previousItems() == null ? List.<CourseAi.Previous>of()
                : request.previousItems().stream()
                        .map(p -> new CourseAi.Previous(p.dayNo(), p.placeName().strip())).toList();
        var plan = ai.recommend(candidates, days, request.prompt().strip(), previous);

        var items = toItems(plan, places, days);
        if (items.isEmpty()) throw new ApiException(ErrorCode.AI_BAD_RESPONSE);
        String comment = plan.comment() == null ? "" : plan.comment().strip();
        return new AiController.Response(comment, blankToNull(cut(plan.title(), TITLE_LENGTH)),
                hashtags(plan.hashtags()), items);
    }

    /** 후보에 없는 식별자, 범위를 벗어난 일차, 중복을 버리고 이름과 좌표는 DB 값으로 채운다. */
    private List<AiController.Item> toItems(CourseAi.Plan plan, List<AiMapper.Place> places, int days) {
        if (plan == null || plan.items() == null) return List.of();
        Map<Long, AiMapper.Place> byId = places.stream()
                .collect(Collectors.toMap(AiMapper.Place::postId, Function.identity()));
        var seen = new HashSet<Long>();
        var picks = plan.items().stream()
                .filter(p -> p != null && byId.containsKey(p.id()) && p.dayNo() >= 1 && p.dayNo() <= days)
                .sorted(Comparator.comparingInt(CourseAi.Pick::dayNo).thenComparingInt(CourseAi.Pick::visitOrder))
                .filter(p -> seen.add(p.id()))
                .limit(MAX_PLACES)
                .toList();

        // 방문 순서는 일차마다 1부터 다시 매긴다.
        var items = new ArrayList<AiController.Item>();
        int day = 0;
        int order = 0;
        for (var pick : picks) {
            order = pick.dayNo() == day ? order + 1 : 1;
            day = pick.dayNo();
            var place = byId.get(pick.id());
            items.add(new AiController.Item(day, order, place.placeName(), place.lat(), place.lng(),
                    visitTime(pick.visitTime()), stayMinutes(pick.stayMinutes()),
                    blankToNull(cut(pick.reason(), MEMO_LENGTH))));
        }
        return items;
    }

    /** 길 등록 규칙(공백 없는 20자 이하, 5개 이하)에 맞는 태그만 남긴다. */
    private static List<String> hashtags(List<String> tags) {
        if (tags == null) return List.of();
        return tags.stream().filter(java.util.Objects::nonNull)
                .map(tag -> tag.strip().replaceFirst("^#+", ""))
                .filter(tag -> !tag.isEmpty() && tag.length() <= HASHTAG_LENGTH && tag.matches("(?U)\\S+"))
                .distinct().limit(MAX_HASHTAGS).toList();
    }

    /** HH:mm 형식만 받는다. */
    private static String visitTime(String time) {
        return time != null && time.strip().matches("([01][0-9]|2[0-3]):[0-5][0-9]") ? time.strip() : null;
    }

    private static Integer stayMinutes(Integer minutes) {
        return minutes != null && minutes >= 1 && minutes <= MAX_STAY_MINUTES ? minutes : null;
    }

    private static String cut(String text, int max) {
        if (text == null) return null;
        String value = text.strip();
        return value.length() <= max ? value : value.substring(0, max);
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text;
    }
}
