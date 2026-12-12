# 도깨비 대전

조선 민담 속 도깨비들이 저승사자 군단과 싸우는 2D 가로 라인 배틀 게임입니다. Android(Kotlin + OpenGL ES 3.0)로 만들었습니다.

## 게임

- 버튼으로 도깨비를 소환하면 알아서 전진해 싸우고, 저승 문을 먼저 부수면 승리
- 도깨비 15종, 5등급, 진화 3단계
- 5구역 25판, 구역마다 보스
- 엽전 항아리, 장승 호통, 강화, 장승 강화, 메밀묵 뽑기, 편성, 미션, 토벌
- 토벌 시간은 서버가 잽니다. 설치마다 고유 ID를 만들어 서버가 ID별로 출발 시각을 적어 두고, 보상을 받을 때 시간이 지났는지 확인합니다. 인터넷 없이 출발한 토벌은 기기 시계로 잽니다.

## 실행

릴리스에서 APK를 받아 설치합니다. Android 7.0 이상에서 동작합니다.

직접 빌드하려면 Android Studio로 열거나 `./gradlew assembleDebug`를 실행합니다.

## 구조

- `app/src/main/assets/battle` : 유닛, 규칙, 스테이지 데이터(JSON)
- `game/battle/data` : 데이터 읽기
- `game/battle/rules` : 강화, 진화, 뽑기, 보상, 미션, 토벌, 저장
- `game/battle/net` : 토벌 시간 서버와 주고받기
- `game/battle/world` : 전투 규칙
- `game/battle/render` : 그리기
- `game/battle/ui` : 화면
- `game/battle/audio` : 소리
- `foundation` : 그리기, 화면 루프 등 기반 코드

- `server` : 토벌 시간 서버(Node.js)

토벌 시간 서버 주소는 `local.properties`의 `dokkaebi.server`에 적습니다. 없으면 토벌 시간을 기기 시계로만 잽니다.

소리 출처는 `SOUND_CREDITS.md`에 있습니다.
