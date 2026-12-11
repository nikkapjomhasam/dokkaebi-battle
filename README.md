# 도깨비 대전

조선 민담 속 도깨비들이 저승사자 군단과 싸우는 2D 가로 라인 배틀 게임입니다. Android(Kotlin + OpenGL ES 3.0)로 만들었습니다.

## 게임

- 버튼으로 도깨비를 소환하면 알아서 전진해 싸우고, 저승 문을 먼저 부수면 승리
- 도깨비 15종, 5등급, 진화 3단계
- 5구역 25판, 구역마다 보스
- 엽전 항아리, 장승 호통, 강화, 장승 강화, 메밀묵 뽑기, 편성, 미션, 토벌

## 실행

릴리스에서 APK를 받아 설치합니다. Android 7.0 이상에서 동작합니다.

직접 빌드하려면 Android Studio로 열거나 `./gradlew assembleDebug`를 실행합니다.

## 구조

- `app/src/main/assets/battle` : 유닛, 규칙, 스테이지 데이터(JSON)
- `game/battle/data` : 데이터 읽기
- `game/battle/rules` : 강화, 진화, 뽑기, 보상, 미션, 토벌, 저장
- `game/battle/world` : 전투 규칙
- `game/battle/render` : 그리기
- `game/battle/ui` : 화면
- `game/battle/audio` : 소리
- `foundation` : 그리기, 화면 루프 등 기반 코드

소리 출처는 `SOUND_CREDITS.md`에 있습니다.
