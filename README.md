# 골프렌드 (GolFriend)

갤럭시탭 등 안드로이드 태블릿용 골프 거리 표시 앱입니다. 현재 위치에서 가장 가까운
골프장을 자동으로 찾고, 홀을 선택하면 뒷핀·중핀·앞핀까지 남은 거리를 미터 단위로
큼직하게 보여줍니다.

## 동작 방식

이 앱은 유료 골프장 GPS 데이터베이스를 쓰지 않습니다(라이선스 계약이 필요해서
가져다 쓸 수 없습니다). 대신 두 가지 방법으로 홀 데이터를 채웁니다.

- **OpenStreetMap 가져오기**: 골프장 관리 화면에서 버튼 하나로 현재 위치 주변의
  OSM 골프 데이터(`golf=green`, `golf=hole` 등 오픈 태깅 스키마)를 [Overpass
  API](https://overpass-api.de)로 조회해, 그린 폴리곤에서 앞/중/뒤 가장자리 좌표를
  자동 계산해 채워 넣습니다. OSM은 [ODbL](https://opendatacommons.org/licenses/odbl/)
  오픈 라이선스라 자유롭게 쓸 수 있지만, 골프장 매핑 커버리지가 지역마다 들쭉날쭉하고
  (한국은 코스별 편차가 큼), 이 좌표는 **그린 모양 기준 추정치**이지 당일 실제
  깃발(핀) 위치가 아닙니다 — 이건 유료 상용 앱들도 동일한 한계입니다(공짜로든
  유료로든 당일 실제 핀 위치를 실시간 공개하는 데이터 소스는 없습니다).
- **수동 기록**: 사용자가 직접 각 홀의 그린에 서서 앞핀/중핀/뒷핀 위치에서 "이
  위치에서 기록" 버튼을 눌러 GPS 좌표를 저장합니다. OSM에 없는 골프장이거나, 더
  정확한(그날그날의 실제 핀에 가까운) 좌표를 원할 때 쓰면 됩니다. 가져오기로 채운
  홀 위에 덮어써서 보정할 수도 있습니다.

라운드 중에는 선택한 홀의 저장된 좌표와 현재 위치 사이의 거리를 실시간으로
계산해 보여줍니다.

- **라운드 화면**: 현재 위치에서 가장 가까운(기록된 핀이 있는) 골프장을 자동
  선택하고, 홀 번호를 고르면 뒷핀/중핀/앞핀까지 거리(m)를 큰 글씨와 그린 도식으로
  표시합니다.
- **골프장 관리 화면**: 골프장/홀을 추가하고, OSM에서 가져오거나 각 핀 위치에
  직접 서서 좌표를 기록합니다.

## 태블릿에 설치하기 (다운로드)

`main` 또는 `claude/**` 브랜치에 push될 때마다 GitHub Actions가 디버그 APK를
빌드해서 **[Releases 탭의 `debug-latest` 릴리스](../../releases/tag/debug-latest)**
에 올려둡니다.

1. 태블릿 브라우저에서 이 저장소의 Releases 페이지를 엽니다.
2. `debug-latest` 릴리스의 `app-debug.apk` 파일을 눌러 다운로드합니다.
3. 처음 설치할 때 "출처를 알 수 없는 앱" 설치를 허용하라는 안내가 뜨면 허용합니다.
4. 다운로드한 apk를 열어 설치합니다.

정식 서명된 배포용 빌드가 아니라 테스트용 디버그 빌드입니다. Actions 탭에서
빌드 로그와 상태를 확인할 수 있습니다(`.github/workflows/build-debug-apk.yml`).

## 프로젝트 구조

```
app/src/main/java/com/earlln/golfriend/
├── data/         Room 엔티티(Course, Hole), DAO, Repository(수동 기록 + OSM 가져오기 병합)
├── location/     FusedLocationProviderClient 래퍼
├── network/      Overpass API 클라이언트, OSM 응답 파서, 그린→핀 좌표 변환
├── util/         Haversine 거리 계산, 가장 가까운 골프장 탐색, 폴리곤 기하 계산
├── viewmodel/    RoundViewModel(라운드), CourseEditViewModel(코스 관리 + OSM 가져오기)
├── ui/theme/     고대비 야외용 Compose 테마
├── ui/components/GreenProfileGraphic, HoleSelector, PinDistanceCard
└── ui/screens/   RoundScreen, CourseEditScreen
```

- Kotlin + Jetpack Compose (Material3), MVVM
- Room으로 로컬에 골프장/홀/핀 좌표 저장
- 위치 권한(`ACCESS_FINE_LOCATION`)과 인터넷 권한(`INTERNET`, OpenStreetMap
  가져오기용)이 필요합니다. 홀 데이터는 모두 기기 로컬 DB에 저장되고, 별도
  서버로 전송되지 않습니다.

## 빌드 방법

Android Studio(최신 버전)에서 프로젝트 루트를 열면 Gradle 동기화가 자동으로
진행됩니다. minSdk 26(Android 8.0) 이상, 태블릿 가로모드에 최적화되어 있습니다.

CLI로 빌드하려면:

```
./gradlew assembleDebug
```

> 이 저장소를 생성한 샌드박스 환경에는 Android SDK가 없고, `dl.google.com`
> (AndroidX/Compose 라이브러리 배포처)과 `overpass-api.de`를 포함한 대부분의
> 외부 호스트가 조직 네트워크 정책으로 막혀 있어, 이 환경에서는 직접 빌드도
> OpenStreetMap 가져오기 응답 실물 확인도 하지 못했습니다(코드는 Overpass QL 문법과
> OSM 태깅 스키마를 기준으로 꼼꼼히 검토했습니다). Android Studio가 설치된
> 일반 네트워크 환경에서 최초 빌드/테스트를 진행해 주세요.

## 사용 순서

1. 앱 실행 후 위치 권한을 허용합니다.
2. 등록된 골프장이 없다면 **골프장 관리**에서 골프장 이름을 추가하거나, "주변
   골프장 가져오기" 버튼으로 OpenStreetMap 데이터를 시도해봅니다.
3. 가져온 홀이 없거나 더 정확한 좌표가 필요하면, 라운드 전(또는 라운드 중) 각
   홀의 앞핀/중핀/뒷핀 위치에 직접 서서 해당 버튼을 눌러 좌표를 기록합니다.
   (한 번 기록해두면 계속 재사용됩니다.)
4. 라운드 화면으로 돌아오면 현재 위치 기준 가장 가까운 골프장이 자동 선택되고,
   홀을 고르면 세 핀까지의 거리가 표시됩니다.
