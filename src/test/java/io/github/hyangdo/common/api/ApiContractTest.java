package io.github.hyangdo.common.api;

import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Import(ApiContractTest.ProbeController.class)
class ApiContractTest {
    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void returnsPageDefaultsAndLongOffset() throws Exception {
        mvc.perform(get("/api/probe").with(user("member")))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"items":[0],"page":1,"size":20,"totalCount":1}
                        """));
        mvc.perform(get("/api/probe?page=2000000000&size=2").with(user("member")))
                .andExpect(jsonPath("$.items[0]").value(3999999998L));
    }

    @ParameterizedTest
    @CsvSource({"?page=0,page", "?size=-1,size", "?size=invalid,size", "/limit,limit", "/limit?limit=0,limit"})
    void reportsInvalidParameters(String suffix, String field) throws Exception {
        mvc.perform(get("/api/probe" + suffix).with(user("member")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value(field))
                .andExpect(jsonPath("$.fieldErrors[0].reason").isNotEmpty());
    }

    @Test
    void distinguishesValidationFromMalformedJson() throws Exception {
        mvc.perform(post("/api/probe").with(user("member")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("nickname"));
        mvc.perform(post("/api/probe").with(user("member")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void preservesSingleAndEmptyResponses() throws Exception {
        mvc.perform(get("/api/probe/limit?limit=1").with(user("member")))
                .andExpect(jsonPath("$.limit").value(1)).andExpect(jsonPath("$.data").doesNotExist());
        mvc.perform(post("/api/probe").with(user("member")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nickname\":\"향도\"}"))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
    }

    @Test
    void formatsSecurityFilterErrors() throws Exception {
        mvc.perform(get("/api/probe"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        // 토큰 인증은 세션을 쓰지 않으므로 CSRF 토큰 없이도 요청을 처리한다.
        mvc.perform(post("/api/probe").with(user("member"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nickname\":\"향도\"}"))
                .andExpect(status().isNoContent());
    }

    @ParameterizedTest
    @CsvSource({"PASSWORD_MISMATCH,400", "LOGIN_FAILED,401", "LOGIN_ID_TAKEN,409",
            "REGION_NOT_FOUND,404", "COURSE_FILE_INVALID,422", "AI_NO_CANDIDATES,422",
            "AI_BAD_RESPONSE,502", "AI_UNAVAILABLE,503", "upload,413", "internal,500"})
    void formatsDomainAndServerErrors(String kind, int expectedStatus) throws Exception {
        var result = mvc.perform(get("/api/probe/error/" + kind).with(user("member")))
                .andExpect(status().is(expectedStatus))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(content().string(not(containsString("internal-secret"))));
        String expectedCode = switch (kind) {
            case "upload" -> "FILE_TOO_LARGE";
            case "internal" -> "INTERNAL_SERVER_ERROR";
            default -> kind;
        };
        result.andExpect(jsonPath("$.code").value(expectedCode));
        if (kind.equals("COURSE_FILE_INVALID")) {
            result.andExpect(jsonPath("$.fieldErrors[0].field").value("items[2].lat"));
        }
    }

    @Test
    void preservesMvcStatusAndHeaders() throws Exception {
        mvc.perform(get("/api/unknown").with(user("member")))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(post("/api/probe/limit").with(user("member")).with(csrf()))
                .andExpect(status().isMethodNotAllowed()).andExpect(header().string("Allow", containsString("GET")))
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }

    // 테스트 전용 경로로 실제 MVC 바인딩과 보안 필터를 함께 검증한다.
    @RestController
    @RequestMapping("/api/probe")
    static class ProbeController {
        record Form(@NotBlank String nickname) {}

        @GetMapping
        PageResponse<Long> page(@Valid @ModelAttribute PageQuery query) {
            return PageResponse.of(List.of(query.offset()), query, 1);
        }

        @GetMapping("/limit")
        Map<String, Integer> limit(@RequestParam @Positive int limit) {
            return Map.of("limit", limit);
        }

        @PostMapping
        ResponseEntity<Void> submit(@Valid @RequestBody Form form) {
            return ResponseEntity.noContent().build();
        }

        @GetMapping("/error/{kind}")
        void fail(@PathVariable String kind) {
            switch (kind) {
                case "upload" -> throw new MaxUploadSizeExceededException(1048576);
                case "internal" -> throw new IllegalStateException("internal-secret");
                case "COURSE_FILE_INVALID" -> throw new ApiException(ErrorCode.COURSE_FILE_INVALID,
                        List.of(new ApiError.FieldError("items[2].lat", "위도를 확인해 주세요.")));
                default -> throw new ApiException(ErrorCode.valueOf(kind));
            }
        }
    }
}
