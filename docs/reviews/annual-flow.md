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

- 원인 합계: 실제 저장의 복사본(건물 48채·주식 8종목·회사 있음)으로 3년 9월부터 4년 2월까지 돌렸다. 매달 원인 합계와 순자산 변화가 1원까지 같았다. 마지막 달에는 유상증자 3,000억, 건물 판매, 주식 매매, 대출 상환 두 건, 리모델링을 몰아넣었다.
- 전체 시험 837건 중 옛 자산 흐름 문구를 보던 1건만 실패했고, 새 화면에 맞게 고친 뒤 통과했다. JS 87건 통과.
- 화면: PC 1440·휴대폰 390, 어두운·밝은 화면에서 자산 흐름 세 탭과 결산 두 장을 확인했다. 넘침 없음, JS 오류 없음. 주식 화면과 주식 분리 창에서도 다시보기·Enter·Esc가 동작했다.
- 옛 결산(2년차)은 등급이 그대로이고 한 장으로 열린다. 없는 해는 404.
- 실제 저장은 읽기만 했다.

## 검수

딥식이 검수 요청함. 결과를 받으면 여기에 적는다.

## 알고 있는 점

- 업데이트 뒤 첫 1일에는 비교할 앞 달이 없어 원인이 비어 있다. 두 번째 1일부터 나온다.
- 업데이트한 해의 월세·주식 손익은 기록을 시작한 달부터 세고 "10월부터 기록"처럼 적는다.
