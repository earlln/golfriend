# 골프렌드 (GolFriend)

갤럭시탭 등 안드로이드 태블릿용 골프 거리 표시 앱입니다. 현재 위치에서 가장 가까운
골프장을 자동으로 찾고, 홀을 선택하면 뒷핀·중핀·앞핀까지 남은 거리를 미터 단위로
큼직하게 보여줍니다.

## 동작 방식

이 앱은 유료 골프장 GPS 데이터베이스를 쓰지 않습니다. 대신 사용자가 직접 각 홀의
그린에 서서 앞핀/중핀/뒷핀 위치를 GPS로 한 번씩 기록해두면(**골프장 관리** 화면),
라운드 중에는 그 좌표와 현재 위치 사이의 거리를 실시간으로 계산해 보여줍니다.

- **라운드 화면**: 현재 위치에서 가장 가까운(기록된 핀이 있는) 골프장을 자동
  선택하고, 홀 번호를 고르면 뒷핀/중핀/앞핀까지 거리(m)를 큰 글씨와 그린 도식으로
  표시합니다.
- **골프장 관리 화면**: 골프장/홀을 추가하고, 각 핀 위치에 서서 "이 위치에서 기록"
  버튼을 눌러 좌표를 저장합니다.

## 프로젝트 구조

```
app/src/main/java/com/earlln/golfriend/
├── data/         Room 엔티티(Course, Hole), DAO, Repository
├── location/     FusedLocationProviderClient 래퍼
├── util/         Haversine 거리 계산, 가장 가까운 골프장 탐색
├── viewmodel/    RoundViewModel(라운드), CourseEditViewModel(코스 관리)
├── ui/theme/     고대비 야외용 Compose 테마
├── ui/components/GreenProfileGraphic, HoleSelector, PinDistanceCard
└── ui/screens/   RoundScreen, CourseEditScreen
```

- Kotlin + Jetpack Compose (Material3), MVVM
- Room으로 로컬에 골프장/홀/핀 좌표 저장
- 위치 권한(`ACCESS_FINE_LOCATION`)이 필요합니다. 인터넷 권한은 사용하지 않습니다
  (모든 데이터가 기기 로컬에 저장됩니다).

## 빌드 방법

Android Studio(최신 버전)에서 프로젝트 루트를 열면 Gradle 동기화가 자동으로
진행됩니다. minSdk 26(Android 8.0) 이상, 태블릿 가로모드에 최적화되어 있습니다.

CLI로 빌드하려면:

```
./gradlew assembleDebug
```

> 이 저장소를 생성한 샌드박스 환경에는 Android SDK와 `dl.google.com`(AndroidX/Compose
> 라이브러리가 배포되는 곳) 접근이 없어 이 환경에서는 직접 빌드 검증을 하지
> 못했습니다. Android Studio가 설치된 환경에서 최초 빌드를 진행해 주세요.

## 사용 순서

1. 앱 실행 후 위치 권한을 허용합니다.
2. 등록된 골프장이 없다면 **골프장 관리**에서 골프장과 홀을 추가합니다.
3. 라운드 전(또는 라운드 중) 각 홀의 앞핀/중핀/뒷핀 위치에 직접 서서 해당 버튼을
   눌러 좌표를 기록합니다. (한 번 기록해두면 계속 재사용됩니다.)
4. 라운드 화면으로 돌아오면 현재 위치 기준 가장 가까운 골프장이 자동 선택되고,
   홀을 고르면 세 핀까지의 거리가 표시됩니다.
