package io.github.hyangdo.common.api;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/** 목록의 시·도 조건. 쉼표로 이어 여러 개를 받는다(예: 수도권은 11,28,41). */
public final class SidoCodes {
    private static final Pattern CODE = Pattern.compile("11|2[6-9]|3[016]|4[134678]|5[012]");

    private SidoCodes() {}

    /** 조건이 없으면 null. 표에 없는 코드가 섞여 있으면 INVALID_REQUEST. */
    public static List<String> parse(String sidoCode) {
        if (sidoCode == null || sidoCode.isBlank()) return null;
        var codes = Arrays.stream(sidoCode.split(",")).map(String::strip).distinct().toList();
        if (!codes.stream().allMatch(code -> CODE.matcher(code).matches())) {
            throw new ApiException(ErrorCode.INVALID_REQUEST);
        }
        return codes;
    }
}
