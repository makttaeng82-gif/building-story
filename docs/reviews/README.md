# 에이전트 리뷰

모든 코딩 작업은 구현자와 무관하게 이 절차를 따른다. 작업별 문서에 변경 내용, 리뷰 결과, 반영 내역을 기록한다.

1. **구현자**가 목적, 완료 기준, 파일 범위, 기준 커밋, 실행한 검증을 적는다. 다른 작업 폴더에서 리뷰하는 경우 리뷰어가 열 수 있는 커밋이나 패치를 지정한다.
2. 구현자는 문서를 **리뷰냥이(DeepSeek)**에게 전달한다. 리뷰냥이는 구현자와 다른 에이전트의 현재 사용 가능 여부와 쿼터를 확인한 뒤 요청을 전달하는 라우터 역할만 한다.
3. **독립 리뷰어**가 로직, 경계값, 회귀를 실제 검토한다. 리뷰냥이는 결과를 전달만 하며 검토 의견을 직접 만들거나 수정하지 않는다. 지적에는 심각도, 파일·라인, 재현 조건, 기대·실제 결과를 적고, 문제가 없으면 검증 범위와 미검증 항목을 남긴다.
4. **구현자**가 리뷰 결과를 확인하고 필요한 내용을 수정한다. 같은 문서에 리뷰 결과, 반영 여부와 재검증을 기록하고 사용자에게 결과를 공유한다.
5. 쿼터 초과 등으로 사용 불가한 에이전트에게는 배정하지 않는다. 현재 독립 리뷰어가 없으면 완료된 리뷰로 표시하지 말고, 문서에 대기 사유와 다음 재시도 시점을 적어 사용자에게 알린다.

Orca 배정 문구는 `[문서 경로]의 비교 범위와 완료 기준을 독립 리뷰어에게 전달하고, 리뷰냥이는 검토하지 말고 회신을 그대로 전달해 줘.`로 통일한다.

## 현재 요청

- [회사 전체 슬롯과 부서 슬롯 구분](company-slots.md): 부서가 0/3인데 "슬롯 부족"이라고만 나오던 화면에 두 슬롯과 이유를 표시.
- [v0.6.7 배포](release-v0.6.7.md): 기업 화면 네 탭, 비서에게 맡기기, 플레이어 제보 수정.
- [주식창에서 종목을 보다가 오류 화면이 뜨는 문제](stock-window-first-view.md): 처음 보는 종목 요청이 겹쳐도 오류가 나지 않게 함. v0.6.7로 배포.
- [기업 화면 정리와 비서에게 맡기기](company-screen-tabs.md): 기업 화면을 네 탭으로 나누고, 결정할 일을 한 목록으로, 부서 업무 맡기기를 한 화면으로 모음. v0.6.7로 배포.
- [v0.6.6 배포](release-v0.6.6.md): 주식창 분리, 내 지분 늘리기, 문자 바로 가기 버튼.
- [내 지분 늘리기와 문자 바로 가기 버튼](ownership-phone.md): 지분을 되찾는 두 방법을 한 칸에 모으고, 단체방 문자에 이동 버튼을 붙임. 코덱스 검수 2회, 배포 차단 문제 없음.
- [주식창 분리](stock-window.md): 주식 화면을 별도 창으로 띄워 부동산·기업과 함께 봄. 코덱스 검수 3회 반영, 사용자 확인 완료.
- [v0.6.5 배포](release-v0.6.5.md): 휴대폰 안건 열기, 현금·예수금 어긋남 수정.
- [두 처리가 겹칠 때 현금·예수금이 어긋나는 문제](player-money-lock.md): 일시정지·대출 매입 등이 매매·입출금과 겹쳐도 계좌가 맞게 함. 리뷰 완료.
- [휴대폰 알림함의 안건 열기가 반응하지 않는 문제](phone-dilemma-open.md): 도시·주식 화면에서도 기업 화면으로 옮겨 가 안건 창을 엶. 리뷰 완료, 사용자 확인 완료.
- [v0.6.4 배포](release-v0.6.4.md): 플레이어 제보 수정(채용 후보 탭, 기업 이름 칸 안내).
- [기업 이름 칸 안내와 채용 후보 바로 보기](company-naming-hiring.md): 설립 화면의 이름 칸을 알기 쉽게 하고, 채용 후보를 별도 탭으로 분리. 리뷰 완료, 사용자 확인 완료.
- [v0.6.3 배포](release-v0.6.3.md): 플레이어 제보 수정(휴대폰 이어 보기, 펫 기록 저장, 계약서를 여는 동안 시간 흐름).
- [계약서를 여는 동안 시간이 흘러 임대 제안이 사라지는 문제](hidden-page-tick.md): 뒤에서 기다리는 화면이 날짜를 넘기지 않게 함. 리뷰 반영, 사용자 확인 완료.
- [펫 경험치 초기화와 휴대폰 작업 유실](pet-save-phone-keep.md): 펫 기록을 저장파일에 보관하고, 날짜가 바뀌어도 휴대폰에서 하던 일을 그대로 이어 줌. 리뷰 반영, 사용자 확인 완료.
- [호감도가 다 차면 선물 버튼이 말없이 사라지는 문제](gift-max-notice.md): 버튼을 "선물 · 완료"로 남기고 호감도 30/30을 함께 표시. 리뷰 지적 없음, 사용자 확인 완료.
- [v0.6.2 배포](release-v0.6.2.md): 플레이어 제보 수정, 연출 순서, 창업 이야기 새 그림.
- [건물 판매 창에 확률과 손익 표시](sale-price-guide.md): 판매가가 확정할 때 정해진다는 안내와 평가율별 확률·손익 추가. 리뷰 지적 없음, 사용자 확인 완료.
- [주식 속보를 누르면 임대 협상 창이 열리는 문제](ticker-stock-link.md): 주식 속보는 종목 화면으로, 임대 제안만 협상 창으로 연결. 리뷰 지적 없음.
- [연출이 이벤트 창 뒤에서 지나가는 문제](effect-order.md): 이벤트 창이나 업데이트 내역이 열려 있을 때 도시 불빛·입주 불빛·현금 증감·칭호 배너·체결 전표가 뒤에서 지나가지 않고 닫힌 뒤 보이도록 수정. 클로드 리뷰 반영, 사용자 확인 완료.
- [창업 이야기 새 그림](founding-story-scenes.md#새-그림-적용-2026-12-26-구현-클로드): 연구원 미팅과 여의도 소문 장면에 새 그림. 제미나이 리뷰 완료, 사용자 확인 완료.
- [v0.6.1 배포](release-v0.6.1.md): v0.6.0 이후 작업을 묶은 배포.
- [v0.6.0 이후 작업 전체 테스트](v061-integration-test.md): 세 에이전트가 나눠 확인하고 서로의 보고를 교차검증. 찾은 문제 수정, 사용자 확인 완료.
- [대출 완납과 특화사업 개업 장면](payoff-opening-scenes.md): 완납 확인서와 영업 신고증에 도장을 찍고 건물에 불이 켜지는 장면. 제미나이 리뷰 지적 없음, 사용자 확인 완료.
- [첫 이야기 화면](opening-story.md): 새 게임의 이야기 4장을 한 장씩 넘기는 화면으로 변경. 클로드 리뷰 반영, 사용자 확인 완료.
- [다음 목표 한 줄](next-goal.md): 초보자 미션 뒤 기업을 세울 때까지 도시 화면에 다음 목표 하나를 보여 줌. 서로 리뷰 반영, 사용자 확인 완료.
- [퇴사 장면](resign-scene.md): 퇴사 고민과 사직서·퇴직금 수령을 풀스크린 장면으로 변경. 서로 리뷰 반영, 사용자 확인 완료.
- [재개발 발표 장면과 오류 4건](redevelopment-and-fixes.md): 사용자 확인 완료, 제미나이 전체 검수 반영.
- [창업 이야기 3종 장면화](founding-story-scenes.md): 연구원 미팅·지원금 100억, 여의도 소문, AI 기업 설립 제안을 풀스크린 장면으로 변경. 사용자 확인 완료, 제미나이 전체 검수 반영.
- [서울 4호 사택 장면과 주식 개방 장면](residence-stock-scenes.md): 총괄비서가 서울 4호에 들어오는 까닭과 주식 개방을 장면으로 보여 줌. 완료.
- [도움말 최신화와 업데이트 안내 창](help-and-update-notice.md): 비서 개편으로 바뀐 것을 옛 저장파일에 한 번 알리고, 도움말을 실제 규칙과 맞춤. 완료.
- [비서 개편 1~4단계 교차검증](secretary-cross-check.md): 네 단계를 합쳐 빠진 곳과 어긋난 곳을 찾아 고침. 완료.
- [비서 개편 4단계](secretary-celebration-stage4.md): 회사를 세운 뒤 생일과 큰 순간의 축하 선물. 완료.
- [비서 개편 3단계](secretary-founding-stage3.md): 단체방 환영 인사와 숙련도·호감도 30 창. 완료.
- [비서 개편 2단계](secretary-gift-stage2.md): 합류 전 문자와 1:1 문자 선물. 상점의 선물 칸을 없앰. 완료.
- [비서 개편 1단계](secretary-recruit-stage1.md): 각 도시 2호에서 비서를 만나고, 담당 도시를 고정하고, 기존 저장파일을 옮김.
- [연속 매입 연출](purchase-scene-swap.md): 날짜가 바뀌는 순간에 사면 연출이 사라지던 문제를 고침.
- [도움말 최신화](help-refresh-v061.md): 틀린 설명을 고치고 v0.6.0 이후 추가된 기능을 넣음.
- [튜토리얼 강조 위치](tutorial-spotlight.md): 숨은 탭을 열고 강조한 곳이 카드에 가리지 않게 함.
- [휴대폰 상단 줄이기](phone-header.md): 휴대폰에서 본문이 일찍 보이도록 상단 줄 수를 줄임.
- [세입자 이름과 사연](tenant-stories.md): 일반 세입자의 이름, 직업, 하는 말 한 줄.
- [사치품 전시장](luxury-showroom.md): 산 사치품만 보이는 전시장과 구매 순간 조명 연출.
- [v0.6 이후 화면·연출 보완 1차](polish-after-v060.md)
- [v0.6.0 배포](release-v0.6.0.md)
- [도시 날씨: 비와 함박눈](city-weather.md)
- [리모델링 반짝임](remodel-shine.md)
- [소리 다듬기: 음량, 입금음 3단계, 현장 소리](sound-polish.md)
- [월세 받는 날](rent-day.md)
- [내가 밝히는 도시](city-lights.md)
- [가이드·튜토리얼 직장 업무 안내와 도움말 최신화](guide-refresh.md)
- [빠진 장면 1단계: 도시 개방과 상장식](scenes-stage1.md)
- [재직 중 직장 업무와 퇴직금 개편](job-tasks.md)
- [v0.6 최종 밸런싱](final-balance-v0.6.md)
- [기업 화면 접기와 가장 크게 움직인 종목의 까닭](company-fold.md)
- [경쟁기업 보완: 엎치락뒤치락하는 순위 다툼](rival-contest.md)
- [주식 개편 의도 확인 뒤 수정](stock-intent-fixes.md)
- [주식 5단계: 소식에서 배당까지 이어 보기](stock-flow-5.md)
- [주식 4단계: 기업끼리 이어지기](stock-links-4.md)
- [주식 개편 점검 결과 수정](stock-audit-fixes.md)
- [주식 3단계: 자세한 기사와 단서](stock-clues-3.md)
- [주식 2단계: 회사의 경영 결정](stock-decisions-2.md)
- [주식 1단계: 기사에서 답 지우기와 새 움직임](stock-liveliness-1.md)
- [인사조직팀이 채용을 늦출 때 안내](hr-hiring-advice.md)
- [v0.5.9 최종 밸런싱: 기업계약](contract-balance.md)
- [사옥·도움말·각종 창·CEO 폰 새 디자인](ingame-premium-windows.md)
- [별도 도움말 화면(/info) 삭제](remove-info-page.md)
- [주식 화면 새 디자인](ingame-premium-stock.md)
- [기업 화면 새 디자인](ingame-premium-company.md)
- [게임 화면 공통 바탕과 도시 화면](ingame-premium-city.md)
- [중견기업 단계와 연간 결산의 회사 성과](company-midsize-stage.md)
- [홈 화면 "내 도시의 저녁"](title-city-evening.md)
- [v0.5.7 배포](release-v0.5.7.md)
- [휴대폰 경매 창 배치](auction-phone-layout.md)
- [주식·기업·사옥·승급 장면](scene-extension.md)
- [건물 매매 장면 견본](building-deal-scene.md)
- [행동 결과 알림과 효과음 기본 볼륨](action-feedback-fixes.md)
- [기업 2차 선택 상세 화면 정리](company-detail-panel.md)
- [기업 2차 초반 안내](company-early-guide.md)
- [기업 2차 승급 카드](company-promotion-card.md)
- [기업 2차 정산 결과 카드](company-settlement-result.md)
- [기업 "지금 할 일" 1차 구현](company-guidance-phase1.md)
- [비서 선물과 호감도 UI](secretary-gift-affinity.md)
- [토스트 알림 유형과 직접 설정](toast-notification-preferences.md)
- [비서 숙련도와 교육 결과](secretary-training.md)
- [선물 상점과 비서 성장 효과 비교](gift-shop-secretary-growth.md)
- [건물 매입·대출 상환 예상 정보](property-purchase-loan-repayment.md)
- [금액 가독성과 알림 설명 줄바꿈](money-readability-alert-copy.md)
- [예약 주문 체결 거래내역 표시](reserved-order-trade-history.md)
- [사용자 경험 개선 최종 점검](final-ux-check.md)
- [최종 점검 P3 후속 수정](final-p3-fixes.md)
- [첫 개발 중 선택](first-product-choices.md)
- [부서 업무의 대가와 퇴사 위험 결함](department-action-tradeoffs.md)
- [주주 명패와 주주총회 투표](shareholder-plaques.md)
- [고객사 목록과 중견계약](company-clients.md)
