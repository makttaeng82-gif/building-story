# 주식창 분리 검수·인계

- 작업 위치 C:/Users/maktt/orca/workspaces/gameproject/stock-window, codex/stock-window, 기준 dd7b73e. 0단계 claude/money-lock 병합은 Claude 담당. 병합 전 동시 거래 안전성 보장 안 됨. 배포 금지.
- 1단계 668d33e. /play가 팝업 소유, /stocks/window 전용 템플릿과 기존 주식 조각 사용. 날짜 전달, 연결 복구, 수동 정지와 이벤트 분리, 팝업 POST 리다이렉트와 세션 검사. Chrome 헤드리스 테스트에서 튜토리얼 중 차단·닫은 후 해제, 새로고침 재연결, 900/1200/1320/1600 × 650 가로 넘침 없음, 가속 61회 tick 중복 0, D60 양쪽 60 확인. 모든 버튼·기업/사옥 이동·차트 병행·로그아웃·매일 새 화면 값 대조·배경음 미확인.
- 2단계 e098300 **작업 중**. app.js에서 호출하는 stockHost.changed 미구현이므로 이 커밋만 실행하면 안 됨. 다음은 stock-window-host.js 양방향 changed, tick 알림 분류, stock-window.js 수신 및 본 창 매입 후 개인 현금 갱신. 실제 매매·입출금·장면 중복 검증 필요.
- 3단계 미완료. long3에서 시세 패널 외 order-preview 14회 추가. 가격 조각·최초 렌더에 입력 수량 미리보기 동봉 검토. 120일·메모리·반복 열기, 양 테마 1320/900 캡처 필요.
- 임시 폴더 C:/Users/maktt/AppData/Local/Temp/windowtest1798359110513 에 init.py(Playwright+Chrome), flow.py(크기/재연결), long3.py(가속 시 환경변수 FAST=1), log, PNG. 임시 src/main의 GameService.completeStory에 주식 해금·현금·예수금 추가한 시험 전용 사본. SERVER_PORT=18754, SPRING_DATASOURCE_URL=jdbc:h2:mem:sw 로 임시 폴더 gradlew.bat bootRun. 종료로 DB 소멸. 실제 data 사용 금지. 임시 소스는 1단계 기준이라 최신 src/main 복사 후 시험용 초기값 다시 적용 필요.
- 인계 시점 서버·브라우저 종료. 원본·실제 세이브 미사용. 리뷰 요청 목록은 병합 담당자가 작성.