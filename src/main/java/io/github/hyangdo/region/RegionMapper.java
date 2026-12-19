package io.github.hyangdo.region;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface RegionMapper {
    record Sido(String sidoCode, String sidoName) {}
    record District(String regionCode, String sigunguName, double centerLat, double centerLng) {}
    record Region(String regionCode, String sidoName, String sigunguName) {}
    record Place(long placeId, String name, String category, String address,
                 String imageUrl, double lat, double lng) {}
    record Search(String regionCode, String category, String keyword, boolean withoutPost,
                  long offset, int size) {}

    List<Sido> provinces();
    List<District> districts(String sidoCode);
    Region region(String code);
    List<Place> places(Search search);
    long count(Search search);
}
