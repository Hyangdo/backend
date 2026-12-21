package io.github.hyangdo.region;

import java.util.List;
import java.util.Set;

import io.github.hyangdo.common.api.ApiException;
import io.github.hyangdo.common.api.ErrorCode;
import io.github.hyangdo.common.api.PageQuery;
import io.github.hyangdo.common.api.PageResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
class RegionController {
    private static final Set<String> CATEGORIES = Set.of("ATTRACTION", "FOOD", "SPECIALTY");
    private final RegionMapper mapper;
    private final NaverGeocoder geocoder;

    @GetMapping("/regions/sido")
    List<RegionMapper.Sido> provinces() {
        return mapper.provinces();
    }

    @GetMapping("/regions")
    List<RegionMapper.District> districts(@RequestParam String sidoCode) {
        if (!sidoCode.matches("[0-9]{2}")) throw new ApiException(ErrorCode.INVALID_REQUEST);
        return mapper.districts(sidoCode);
    }

    @GetMapping("/regions/resolve")
    RegionMapper.Region resolve(@RequestParam double lat, @RequestParam double lng) {
        if (!(lat >= 33 && lat <= 39 && lng >= 124 && lng <= 132)) {
            throw new ApiException(ErrorCode.REGION_NOT_FOUND);
        }
        return geocoder.resolve(lat, lng).map(mapper::region)
                .orElseThrow(() -> new ApiException(ErrorCode.REGION_NOT_FOUND));
    }

    @GetMapping("/public-places")
    PageResponse<RegionMapper.Place> places(@RequestParam String regionCode,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "false") boolean withoutPost,
            @Valid @ModelAttribute PageQuery page) {
        if (!regionCode.matches("[0-9]{5}") || (category != null && !CATEGORIES.contains(category))) {
            throw new ApiException(ErrorCode.INVALID_REQUEST);
        }
        var search = new RegionMapper.Search(regionCode, category, keyword.strip(), withoutPost,
                page.offset(), page.size());
        return PageResponse.of(mapper.places(search), page, mapper.count(search));
    }
}
