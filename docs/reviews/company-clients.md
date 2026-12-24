# 고객사 목록과 중견계약

## 요청

- 부동산의 "다음 건물 해금"처럼 기업에도 다음 목표를 만든다. 사용자가 확정한 조건표를 그대로 쓴다.
- 중견기업에 이용료 8~12%인 중견계약을 추가한다.
- (2차) 고객사를 고르면 확인을 받고 바로 협상해 수주까지 이어지게 한다. 다음 정산을 기다리는 흐름은 너무 수동적이라는 사용자 의견을 따랐다.
- 최종 밸런스는 모든 작업이 끝난 뒤 한꺼번에 맞춘다. 이번에는 고객사 수치를 파일 하나(`service/CompanyClientCatalog`)에 모아 둔다.

## 비교 범위

`16128d2`와 작업 폴더의 차이 중 아래 파일.

- `domain/CompanyCustomerContractType`, `CompanyGrowthStage`, `CompanyLaunchDirection`, `PlayerCompany`
- `service/CompanyClientCatalog`, `CompanyMajorWorkUsageService`, `CompanyClientService`, `CompanyCustomerContractService`, `CompanyNextStepService`, `CompanyListingBenefitService`, `CompanySchemaMigration`
- `web/CompanyClientBoardAssembler`, `CompanyClientBoardView`, `CompanyController`, `CompanyPageModelAssembler`, `CompanyPromotionView`
- `templates/fragments/company-clients.html`, `main-company-panel.html`, `main-phone.html`, `main.html`
- `static/company-clients.css`, `help-modal.js`, `app.js`, `decision-sheet.js`
- `CompanyClientTests`, `CompanySchemaMigrationTests`, `CompanyCustomerContractListingBenefitTests`, `CompanyListingBenefitServiceTests`, `CompanyPromotionTests`, `CompanySettlementServiceTests`, `src/test/js/scenes.test.mjs`

## 바뀐 문제

계약 조건이 "지금 내 제품 점수 - 몇 점"으로 정해져, 제품이 좋아질수록 조건도 같이 올랐다. 채워야 할 목표가 될 수 없었다. 이제 조건은 고객사마다 고정이다.

## 규칙

- 고객사 22건의 성능·안정성·보안성 조건과 이용료 비율은 `CompanyClientCatalog`에 있다.
- 고객사를 누르면 계약 내용(조건, 이용료, 구축비, 기간, 부서, 위험)이 나오고, 「계약하기」를 누르면 그 자리에서 계약해 구축을 시작한다. 계약서에 조건이 적히고 고객이 서명한 뒤 「수주」 인장이 찍힌다.
- 바로 계약하려면 조건 충족, 단기사업 1건 완료, 계약 한도, 회사 업무 슬롯 2개, 두 부서의 여유가 필요하다. 안 되면 이유를 적고(슬롯이 모자라면 지금 슬롯을 쓰는 일의 이름과 개수까지), 「다음 고객으로 정하기」와 「…올리러 가기」를 보여 준다.
- 제안을 수락할 때와 직접 협상할 때 같은 검사(`blocker`)와 같은 처리(`start`)를 쓴다.
- 구축 중이어도 슬롯과 한도가 남으면 다른 고객사와 계약할 수 있다. 구축 중에도 남은 제안은 화면에 보인다.
- 고르지 않으면 지금 조건이 되는 가장 큰 새 고객, 없으면 가장 쉬운 새 고객이 다음 고객이다.
- 고객사가 먼저 보내는 제안은 기존처럼 매월 확률로만 온다. 남은 제안이나 구축·정산 중인 계약이 있으면 오지 않는다.
- 시험계약 1건을 끝내야 일반계약부터 고를 수 있다(기존 규칙).
- 계약한 뒤에는 안정성·보안성이 조건보다 5까지 낮아져도 위반이 아니다. 구축 검수도 같다. 성능에는 여유가 없다.
- 고객사 주식 5% 이상(대주주)이면 그 회사의 안정성·보안성 조건이 5씩 낮아진다. 한울리는 상장하지 않아 해당 없다.
- 상장 혜택(대형 10/2/2, 전략 20/3/3)과 규제 사건(보안성 +10)은 그대로 더한다.
- 이미 받은 제안과 계약은 저장된 조건을 그대로 쓴다.

## 완료 기준

1. 고객사 조건이 내 제품 점수에 따라 바뀌지 않는다.
2. 조건을 모두 채운 고객사와는 정산을 기다리지 않고 바로 계약되고, 한 가지라도 모자라면 서버에서도 계약되지 않는다. 두 번 눌러도 계약은 하나다.
3. 단계가 안 된 고객, 진행 중인 고객, 없는 고객은 서버에서도 고르거나 계약할 수 없다.
4. 예전 저장(계약 종류 열이 H2 ENUM)에서 중견계약을 저장할 수 있다.
5. 기업 화면의 조회 140회 미만, HTML 35만 자 미만을 지킨다.
6. 다크·라이트, 390·1440·2530px에서 넘치거나 읽기 어려운 곳이 없다.

## 확인 결과

- JS 테스트 21건 통과. 전체 Java 테스트 567건 중 실패 0건, 건너뜀 0건(최종 코드). 앞서 돌린 한 번에서는 씨앗 없는 난수로 주식 뉴스 수를 재는 `companyNewsFrequencyStaysInTargetBand`가 상한 12.0에 12.2로 실패했다. 이번 변경에는 주식·뉴스 코드가 없다.
- `CompanyClientTests`: 고정 조건, 즉시 계약(한 가지 모자랄 때, 모두 채웠을 때, 두 번 눌렀을 때), 계약할 수 없는 이유(단계, 슬롯, 한도, 단기사업), 다른 제안이 있을 때, 고르지 않았을 때의 다음 고객, 대주주 경계, 계약 중 여유 5, 화면·목록·계약 창, 트랜잭션 없는 실제 요청, 이용료 범위.
- `CompanySchemaMigrationTests`: ENUM 열이 문자열 열로 바뀐다. 실제 예전 저장을 복사한 두 벌에서도 확인했다.
- 실제 게임(저장 복사본): 모터라인 계약 창을 열어 계약하자 계약서 장면 뒤 바로 구축 중이 되었다. 구축 업무는 두 부서에 한 건씩 배정됐다. 목록으로 돌아가기, 성능 올리러 가기, 다음 고객으로 정하기, 장면 건너뛰기도 눌러 확인했다.
- 브라우저: 다크·라이트 × 390·1440·2530px에서 넘침 없음, JS 오류 0건.
- 기업 화면 조회 140회 미만, HTML 35만 자 미만(10년 저장 기준 테스트).

### 확인 중 고친 것

- 목록을 기업 화면에 바로 넣으면 HTML 상한을 넘어, 누를 때 불러오는 창으로 옮겼다.
- 목표 안내만 넣어도 상한에 걸릴 만큼 여유가 없어, 휴대폰 단체방의 반복되는 메시지 칸에서 줄바꿈 공백을 뺐다. 표시되는 내용은 같다.

- 계약 창이 테스트에서는 열리고 실제 서버에서는 열리지 않았다(트랜잭션 밖에서 플레이어를 읽음). 날짜를 넘겨 고치고, 트랜잭션 없이 여는 테스트를 추가했다.

### 알고 있는 점

- 정산을 기다리지 않고 계약하므로 계약이 예전보다 빨리 찬다. 마케팅·외부 사건은 고객사가 먼저 보내는 제안의 확률에만 영향을 준다. 최종 밸런스 때 함께 본다.
- `CompanyPolishEnhancementsTests`는 일부 메서드만 골라 돌리면 `stage15`, `stage18`이 실패한다. 변경 전 `16128d2`에서도 똑같이 실패한다(회사 번호에 따라 사건이 달라짐).

## 독립 검토

### 1차 (정산 때 제안이 오던 판)

P0·P1 없음, P2 2건.

- 제품 출시 전에도 주소를 직접 열면 고객사 목록이 나옴: 고쳤다. 고치기 전 실패하고 고친 뒤 통과하는 테스트(`clientListIsClosedBeforeTheFirstLaunch`)를 추가했다. 이 수정 뒤에는 `CompanyClientTests` 10건만 다시 돌렸다.
- `help-modal.js`의 `?v=` 값이 그대로라 예전 파일이 캐시될 수 있음: 바꾸지 않았다. 정적 파일은 `Cache-Control: no-cache`로 나가 브라우저가 쓸 때마다 새 파일인지 확인한다(응답 헤더로 확인).

### 2차 (고르면 바로 계약하는 판)

P0·P1·P2 없음. 코드를 읽어 검토했고 테스트는 구현한 쪽에서 돌렸다.

### 3차 (슬롯을 쓰는 일의 이름, 「계약하기」 버튼)

P0·P1·P2 없음. 슬롯을 쓰는 일 7곳의 이름과 개수가 실제 예약과 모두 맞는 것을 코드로 대조했다.
