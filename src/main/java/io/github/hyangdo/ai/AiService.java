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

    private final AiMapper mapper;
    private final CourseAi ai;

    AiService(AiMapper mapper, CourseAi ai) {
        this.mapper = mapper;
        this.ai = ai;
    }

    AiController.Response recommend(AiController.Request request) {
        int days = request.days() == null ? 1 : request.days();
        var places = mapper.candidates(request.sidoCode(), MAX_CANDIDATES);
        if (places.isEmpty()) throw new ApiException(ErrorCode.AI_NO_CANDIDATES);

        var candidates = places.stream().map(p -> new CourseAi.Candidate(p.postId(), p.title(), p.category(),
                p.placeName(), p.lat().doubleValue(), p.lng().doubleValue(),
                cut(p.content(), SUMMARY_LENGTH))).toList();
        var plan = ai.recommend(candidates, days, request.prompt().strip());

        var items = toItems(plan, places, days);
        if (items.isEmpty()) throw new ApiException(ErrorCode.AI_BAD_RESPONSE);
        String comment = plan.comment() == null ? "" : plan.comment().strip();
        return new AiController.Response(comment, items);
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
            items.add(new AiController.Item(day, order, place.placeName(), place.lat(), place.lng(), null, null,
                    blankToNull(cut(pick.reason(), MEMO_LENGTH))));
        }
        return items;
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
