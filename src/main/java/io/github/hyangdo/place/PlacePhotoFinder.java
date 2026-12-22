package io.github.hyangdo.place;

import java.math.BigDecimal;

/** 장소의 대표 사진 주소를 찾는다. 못 찾았거나 찾는 데 실패하면 null이다. 예외를 던지지 않는다. */
interface PlacePhotoFinder {
    String find(String placeName, BigDecimal lat, BigDecimal lng);
}
