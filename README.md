# 🐨 Koala

출근 셔틀 시간과 수면 주기(90분)에 맞춰 **언제 자야 하는지** 알려주는 안드로이드 앱.

## 주요 기능

- **지금 누우면?** — 잠드는 시간(15분) 후 90분 주기마다 기상 후보를 만들고,
  🚿 씻음(준비 30분) / 💨 안 씻음(10분) 각각 탈 수 있는 셔틀과 ⭐ 최적 기상시간을 보여줌
- **기상시간까지 몇 주기?** — 내일 계획된 기상시간까지 남은 주기 수, 주기 중간에 깨면
  "몇 시에 누우면 딱 맞는지" 안내
- **셔틀Go 공유 받기** — 셔틀Go 노선 카드에서 `공유 → Koala` 하면 내일 탈 버스로 기록하고
  바로 지금 기준 취침 시간을 안내 (노선·최초 출발·탑승시각·목적지 자동 인식)
- **출발지가 가까운 노선** — 최초 출발 → 탑승이 5분 이내면 버스가 일찍 올 수 있으므로
  최초 출발 시각까지 정류장 도착을 기준으로 계산
- **요일별 기본값** — 기본 기상시간, 버스/수영/쉬는 날, 씻기 여부
- **기록 & 학습** — "지금 잘게요 / 일어났어요" 기록, 지난주 기록으로 기상시간·준비시간 보정
- **위젯** — 홈 화면에서 "지금 누우면 몇 시 기상 → 몇 시 버스" 확인
- **자동 업데이트** — 앱 실행 시 GitHub Release 최신 버전을 확인해 APK 자동 다운로드
  (설치 버튼은 안드로이드 정책상 한 번 눌러야 함)

고정값(설정에서 변경 가능): 도보 7분(동탄 힐스테이트 → 한신더휴 2215동), 정류장 여유 3분,
잠드는 시간 15분, 주기 90분.

## 빌드

GitHub Actions(`.github/workflows/build.yml`)가 push 마다 테스트 + 디버그 APK 를 만듭니다.
push 마다 서명된 APK 가 Release 로 자동 발행됩니다 (아래 참고).

로컬: Android SDK 설치 후 `./gradlew testDebugUnitTest assembleDebug`

## 릴리즈 & 자동 업데이트

앱은 실행할 때 `https://api.github.com/repos/yuchoi-bb/sleeptime/releases/latest` 를 확인해서
현재 버전보다 새 버전이면 `.apk` 를 내려받습니다.

**push 할 때마다 자동 배포**: `.github/workflows/build.yml` 이 테스트 후 서명된 APK 를 만들어
`v<version.txt>.<커밋 수>` (예: `v0.1.27`) Release 로 올립니다. 따로 릴리즈를 만들 필요가 없어요.
큰 변경이 있을 때만 `version.txt` 의 앞자리(예: `0.1` → `0.2`)를 올리면 됩니다.

### 서명 키 설정 (최초 1회)

업데이트 설치가 되려면 **매번 같은 키로 서명**해야 합니다. 키를 만들고 저장소 Secrets 에 등록하세요.

```bash
keytool -genkeypair -v -keystore koala.jks -alias koala -keyalg RSA -keysize 2048 -validity 10000
```

```bash
base64 -w0 koala.jks
```

GitHub 저장소 → Settings → Secrets and variables → Actions 에 추가:

| 이름 | 값 |
|---|---|
| `KEYSTORE_BASE64` | 위 base64 출력 |
| `KEYSTORE_PASSWORD` | 키스토어 비밀번호 |
| `KEY_ALIAS` | `koala` |
| `KEY_PASSWORD` | 키 비밀번호 |

`koala.jks` 파일은 저장소에 올리지 말고 안전한 곳에 보관하세요 (잃어버리면 앱을 지우고 다시 설치해야 함).
