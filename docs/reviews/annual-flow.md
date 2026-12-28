# 연간 결산 두 장과 자산 흐름

- 기준 커밋: v0.6.10 `f5134c1`
- 시안(사용자 승인): `docs/mockups/annual-flow/annual-flow-mock-1.html` — 브라우저로 바로 열린다
- 통합 브랜치: `claude/annual-flow` · 최종 판단과 통합은 클로드 · 검수는 딥식이에게 직접

## 정해진 것

- 개인 결산과 회사 결산을 두 장으로 나누고 도장을 각각 찍는다. 회사가 없으면 한 장이다.
- 개인 등급은 재산만 본다. 기준은 지금과 같다. 승급으로 한 단계 올리던 규칙은 없앤다.
- 회사 등급은 네 가지를 센다: 작년보다 매출 증가, 작년보다 이용자 증가, 연 영업이익 흑자, 대상 수상 또는 승급. 4개 S, 3개 A, 2개 B, 그 아래 C.
- 이미 받은 결산의 등급과 내용은 바꾸지 않는다. 없는 기록은 지어내지 않는다.
- 자산 흐름은 탭 세 개(요약, 이번 달 내역, 지난 결산). 회사에 넣은 돈은 손익과 따로 적고, 회사 지분은 순자산에 더하지 않는다.
- 게임을 무겁게 하지 않는다. 날마다 하는 조회를 늘리지 않고, 기록은 매월 1일에 한 번만 남긴다.

## 나눈 일

공통 자료 모양은 `AnnualReviewView`, `AssetFlowView`, `AssetYearSummary`다. 바꿔야 하면 먼저 클로드에게 알린다.

| 담당 | 할 일 | 고치는 파일 |
|---|---|---|
| 클로드 | 매월 1일 자산 기록, 지난달 원인 계산, 건물별 1년 월세, `AssetYearSummary`·`AssetFlowView` 만들기, 통합 | `MonthlyAssetFlow`, `GameController.assetFlow`, `OwnedBuilding`, 새 `Asset*` 파일, `SettlementService`의 월 기록 줄 |
| 코덱스 | 결산 저장, 회사 등급·올해의 기록·비서 한마디, `AnnualReviewView` 만들기, 지난 결산 주소 | `SettlementService`의 결산 발행 블록, `CompanyAnnualResult*`, 새 `AnnualReport*`·`AnnualReview*` 파일, `GameController`의 새 주소, `MainPageModelAssembler` 321행 |
| 제미나이 | 결산 두 장 화면·도장·종이 넘김, 자산 흐름 세 탭 화면 | 새 `fragments/annual-review.html`, `annual-review.css`, `annual-report-scene.js`, `asset-flow-tabs.js`, `main-asset-flow.html`, `asset-flow.css`, `main-modals.html` 결산 부분, `app.js`의 결산·자산 흐름 여는 줄 |

## 화면 약속

- 모델 이름: 결산 `annualReview`(볼 결산이 없으면 null), 자산 흐름 `assetFlow` + 기존 `netWorthTrend`, `assetMix`
- 조각: `fragments/annual-review :: pages(review, replay)`. `replay=false`면 마지막 단추가 기존 `/annual-report/dismiss` 전송, `true`면 닫기다.
- 지난 결산: `GET /annual-report/{year}`가 위 조각을 `replay=true`로 돌려준다. 없는 해는 404.

## 검증

(각 담당이 자기 브랜치 문서에 적고, 통합 뒤 여기에 모은다)
