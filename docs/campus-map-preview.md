# 학교 지도 미리보기

로그인 후 하단 바에서 **택시 → 검색 → 지도** 순서의 마지막 탭을 연다. 디버그 빌드에서는 앱 목록의 **학교 지도 미리보기**로 로그인 없이 같은 화면을 열 수 있다.

## 실행

디버그 APK를 빌드하고 설치한 후 앱 목록의 **학교 지도 미리보기**를 연다.
기존 앱과 같은 패키지이므로 설치 서명도 같아야 한다. 서명이 다르면 기존 앱을 삭제하지 않고 별도 테스트 기기를 사용한다.

```shell
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n org.sparcs.soap/org.sparcs.soap.campusMap.CampusMapPreviewActivity
```

미리보기 Activity와 전용 런처는 `src/debug`에만 포함된다. 카카오맵은 인터넷 연결과 기존 앱 키/서명 키 해시 등록이 필요하다.
지도 오류가 발생해도 장소 목록과 검색을 사용할 수 있으며 지도는 재시도할 수 있다.

## 구성과 참고 구현

[app-ios feat@maps-ui](https://github.com/sparcs-kaist/app-ios/tree/feat%40maps-ui)의 구성과
[feat@maps](https://github.com/sparcs-kaist/app-ios/tree/feat%40maps)를 비교하여 구현했다.

- `CampusMapScreen`: 지도 화면 조립, 검색/선택/필터 상태, Material BottomSheetScaffold
- `components`: 기존 MaterialSearchField를 사용하는 검색, FilterChip, 장소 카드/행
- `detail`: 장소 정보, 메뉴, 운영시간, OLEV 출발 카드/정류장, 리뷰 입력
- `CampusKakaoMap`: SDK 수명주기, 마커, 카메라, 위성 지도, OLEV 경로/버스 표시
- `CampusMapModels`, `CampusMapViewModel`: 화면 데이터와 메모리 내 저장/리뷰 상태
- `src/debug/assets/campus-map.json`: iOS 예시의 장소 57개, 메뉴 13개, 정류장 11개

기존 앱의 `Theme`(MaterialExpressiveTheme), 검색창을 재사용한다. 장소 상세는 섹션 제목과 간격으로 내용을 구분한다.
버튼의 Expressive shapes, 강조 타이포그래피, LoadingIndicator, Material 카드/칩/시트를 사용한다.
iOS의 glass UI를 복제하지 않는다.

## 현재 동작

- 한글/영문 이름, 건물 번호, 별명 검색(예: `카마`, `N11`, `Kaimaru`)
- 주변·식사·카페·OLEV·편의시설·학습·기숙사·건강/운동 필터
- 지도 마커/하단 카드 선택, 장소 저장/해제, 상세 시트 확장, 건물 내부 시설 이동
- 예시 메뉴, 주간 운영시간, 리뷰 별점/텍스트/사진 선택/수정/삭제/추천
- OLEV 경로와 시간표 기반 예시 버스 위치, 정류장 선택, 다음 출발 시간
- 일반/위성 지도, 확대/축소, 예시 기준 위치로 이동
- 사용자 조작 시 카카오맵 길찾기/장소 열기, 전화 앱 열기, Android 공유, 위치 복사, 정보 수정 메일 초안

디버그 미리보기에서 사용하는 장소·메뉴·시간표·리뷰는 예시 데이터다. 기준 위치는 GPS가 아닌 고정 좌표다.
iOS 원본도 OLEV 정류장 사이 시간을 2분으로 가정하므로 이 화면의 도착/버스 위치는 실시간 정보가 아니다.
설명/메뉴는 iOS 디자인용 예시를 그대로 사용하며 실제 운영 정보로 검증하지 않았다.
리뷰 사진은 기기에서 선택한 URI만 사용하며 업로드하지 않는다. 리뷰/저장 목록은 서버에 전송하거나 디스크에 저장하지 않는다.
Activity 재생성에서는 ViewModel이 유지하고, 프로세스 종료 후에는 초기 예시로 돌아간다.

## 일반 지도 탭

앱은 저장된 캠퍼스 장소 220개를 먼저 표시하고 Buddy 서버의 장소 목록과 상세 정보를 조회한다. 목록을 갱신할 수 없으면 학교 지도 제목의 메뉴에서 다시 시도할 수 있다.

도보 길찾기는 출발 장소를 고른 뒤 기기에 저장된 캠퍼스 보행로로 계산한다. 서버에서 받은 장소 사이에 로컬 경로가 없으면 인증된 Buddy 도보 경로 API를 호출한다. 같은 지도 세션에서는 조회한 경로를 재사용한다.

보행로 데이터의 출처는 [OpenStreetMap 기여자](https://www.openstreetmap.org/copyright)이며 [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/)으로 제공된다.

## 검증 명령

```shell
./gradlew :app:testDebugUnitTest --tests "org.sparcs.soap.campusMapTests.*"
./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=org.sparcs.soap.CampusMapUiTest,org.sparcs.soap.CampusMapPreviewTest
```

UI 테스트는 지도 슬롯을 대체하여 검색/필터/저장/리뷰를 확인한다. 실제 SDK 테스트는 인터넷 연결이 있는 기기에서
지도 로딩, 상세 시트, Activity 재생성과 선택 복원, OLEV 필터를 확인하고 스크린샷을 저장한다.
