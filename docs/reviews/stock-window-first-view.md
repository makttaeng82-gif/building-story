# 주식창에서 종목을 보다가 오류 화면이 뜨는 문제

- 제보: 분리한 주식창에서 종목을 다섯 번쯤 보면 "게임 화면을 불러오지 못했습니다"가 뜬다(v0.6.6).
- 담당: 클로드. 브랜치 `claude/company-screen`에 있으나 커밋이 따로라 단독으로 옮길 수 있다.

## 원인

- 종목을 처음 보면 상장 기록을 저장한다(`CompanyMilestoneService.ensureHistory`). 같은 종목을 처음 여는 요청이 둘 겹치면(더블클릭, 새로고침, 날짜가 바뀌며 다시 받기) 두 번째가 유니크 제약에 걸려 500이 된다. v0.6.6에서 `cloudnine`을 겹쳐 열어 재현했다.
- 따로 확인한 것: 플레이어 행이 2초 넘게 잠겨 있으면 주식창이 잠금을 기다리다 같은 화면으로 끝난다. 일부러 4초 잠가 재현했고, 실제 진행 중에는 재현하지 못했다.
- 제보자의 `game.log`는 받지 못했다. 위 원인이 제보와 같은 화면, 같은 조건(여러 종목을 처음 봄)을 만들지만 같은 오류라고 확정한 것은 아니다.

## 고친 것

- `ensureHistory`: 기록이 없을 때만 플레이어를 잠그고 다시 확인한 뒤 저장한다.
- `ProductLifecycleService.ensureInitialized`: 제품 정보도 처음 볼 때 저장하므로 같은 방식으로 고쳤다(코덱스 검수에서 발견).
- `application.properties`: 잠금 대기를 2초에서 5초로 늘렸다. 처음에는 10초였으나, 화면 쪽이 8초에 포기하므로(`bgm-host.js`, `stock-window.js`) 그보다 짧게 줄였다.

## 확인

- `PlayerMoneyConcurrencyTests.openingAnUnseenStockTwiceRecordsItsListingOnce`: 수정 전 실패(유니크 제약), 수정 뒤 통과.
- `openingAnUnseenStockTwiceRecordsItsProductsOnce`: 수정 전 실패, 수정 뒤 통과. 제품 기록을 지우고 12종목을 세 번씩 겹쳐 세 차례 열어 108건 모두 200(v0.6.6은 1건 500).
- 처음 보는 종목 12개를 세 번씩 겹쳐 세 차례(108건) 열어 모두 200. 4초 잠금에서도 200.

## 봐 줄 곳

- 잠금 대기 5초가 다른 처리(매매, 날짜 진행)에 나쁜 영향을 주는지, 교착이 길어질 경로가 있는지.
- `ensureHistory`를 부르는 곳 가운데 이미 다른 행을 잠근 채 들어오는 경로.
