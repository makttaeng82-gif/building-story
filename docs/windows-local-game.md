# Windows 로컬판

## 플레이

1. `BuildingStory-Windows.zip`을 풀고 `BuildingStory.exe`를 실행한다. 실행 파일과 같은 폴더의 `app`, `runtime` 폴더는 함께 둔다.
2. 기본 브라우저에서 새 게임을 시작하거나 기존 저장 슬롯을 선택한다. 실행 창의 **게임 열기** 버튼으로 탭을 다시 열 수 있다.
3. 실행 창에서 **게임 종료**를 누르거나 실행 창을 닫는다. 브라우저 탭만 닫으면 게임 실행 창은 유지된다.

저장 슬롯에 처음 들어가면 **직접 설정** 또는 **자동 설정**을 선택한다. 자동 설정은 기본 이름·직업·사진을 사용한다. 이후 **설정 → 설정하기 → 화면·연출 → 인물 설정**에서 비서의 표시 이름·직업·사진을 바꿀 수 있다. 사용자 사진은 세이브 DB에 함께 저장된다.

저장 파일과 로그는 실행 파일 옆의 `data` 폴더에 생성된다. 압축은 문서 폴더처럼 쓰기 권한이 있는 곳에 푼다. 게임을 종료한 뒤 폴더 전체를 옮기거나, 새 버전의 폴더에 기존 `data` 폴더를 옮기면 이어할 수 있다.

설치 폴더에 저장이 없으면 이전 로컬판의 `%LOCALAPPDATA%\BuildingStory\building-story.mv.db`를 가져온다. 이전 웹판 세이브는 양쪽 게임을 종료한 상태에서 실행 파일 옆 `data\building-story.mv.db`에 둘 수 있다. 그 위치에 저장이 있다면 먼저 백업한다.

## 빌드

기존 설치용 자동 업데이트는 `.\scripts\build-release-jar.ps1 -Version x.y.z`로 버전 JAR을 만든 뒤 GitHub 릴리스에 업로드한다. 아래 Windows 패키지 빌드는 새 설치본이 필요한 경우에만 사용한다.

Windows에서 `jpackage.exe`가 포함된 JDK 21 이상으로 프로젝트 루트에서 실행한다.

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\package-windows.ps1 -JdkHome 'C:\path\to\jdk'
```

결과물은 `build/windows/<timestamp>/`에 생성된다. 배포용 빌드에는 재배포 가능한 JDK를 사용한다. Java 런타임과 게임 코드가 ZIP에 포함된다.
