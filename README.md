# 수면 주기 (sleeptime)

내일 탈 출근 버스(H1행 / DSR행)를 고르면, 지금 잠들 때 몇 주기를 잘 수 있는지와 기상 시간을 알려주는 안드로이드 앱.

- 일어나야 할 시간 = 버스 시간 − 준비 시간 (10분 / 30분 바로가기, ±5분)
- 잠드는 시간 15분, 1주기 90분 기준
- 6주기보다 더 잘 수 있으면 6주기에 맞는 취침 시간을 추천

버스 시간표는 `app/src/main/java/com/sleeptime/app/data/Bus.kt` 의 `Timetable` 에서 바꾼다 (지금은 예시).

## 빌드

```
./gradlew assembleDebug      # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest  # 계산 로직 테스트
```
