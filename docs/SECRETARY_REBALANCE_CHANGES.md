# 비서 밸런스 개편 및 기업 법인세 감면 변경 기록 (`v0.3.3`)

## 개요
- 부동산 모드 비서 6명의 호감도 만렙(Lv.30) 기준 실용성을 고르게 확보하면서도, 후반 도시 비서일수록 완만하게 우상향하도록 능력을 리밸런싱했습니다.
- 기업 모드 전략재무팀(김채린)의 재무 전망 오차 감소(정보 정확도)에 더해 실전 재무 효과인 **분기 법인세 감면**을 추가했습니다.
- 도움말, 도감, 시작 화면 패치노트를 최신화하고 버전을 `0.3.3`으로 올렸습니다.

## 변경 상세

### 1. 부동산 비서 6명 호감도 능력 개편
- 수정 파일:
  - `src/main/java/com/game/buildingstory/service/SecretaryCatalog.java`
  - `src/main/java/com/game/buildingstory/service/SecretaryOperationsService.java`
  - `src/main/java/com/game/buildingstory/service/BuildingTradeService.java`
- 호감도 1당 / 30(만렙) 기준 수치:
  - `secretary-1` 설아름 (청주): 월세 `+0.2%` (`+6%`) · 자동수리 수리비 `-1.5%` (`-45%`)
  - `secretary-2` 설하은 (세종): 월세 `+0.25%` (`+7.5%`) · 퇴거확률 `-0.4%` (`-12%`)
  - `secretary-3` 이다은 (대전): 월세 `+0.3%` (`+9%`) · 입주확률 `+0.6%` (`+18%`)
  - `secretary-4` 한아리 (부산): 월세 `+0.4%` (`+12%`) · 자동수리 수리비 `-0.5%` (`-15%`)
  - `secretary-5` 김채린 (인천): 월세 `+0.45%` (`+13.5%`) · 건물대기시간 `-0.6%` (`-18%`)
  - `secretary-6` 신수아 (서울): 월세 `+0.5%` (`+15%`) · 건물대기시간 `-1.0%` (`-30%`)

### 2. 기업 모드 전략재무팀(김채린) 법인세 감면 추가
- 수정 파일:
  - `src/main/java/com/game/buildingstory/service/CompanySecretaryService.java`
  - `src/main/java/com/game/buildingstory/service/CompanySettlementService.java`
  - `src/main/java/com/game/buildingstory/web/CompanyPageModelAssembler.java`
- `corporateTaxReductionPercent(company)`: 기업 숙련도 단계(1~5)당 `2%`, 최대 `10%` 감면
- `corporateTaxMultiplier(company)`: `1.0 - corporateTaxReductionPercent(company) / 100.0`
- `CompanySettlementService.quarterlyTaxIfDue()`에서 분기 법인세 계산 시 `corporateTaxMultiplier`를 곱해 실제 세금을 감면

### 3. 문서·UI·버전업
- `src/main/resources/templates/info.html`: 전략재무팀 비서 안내에 법인세 감면 추가
- `src/main/resources/static/help-modal.js`: 비서 6명 요약 및 기업 배치 효과 최신화
- `src/main/resources/templates/local-saves.html`: 시작 화면 패치노트에 `v0.3.3` 항목 추가
- `src/main/resources/game-version.properties`: `0.3.2` → `0.3.3`

### 4. 테스트
- `BuildingStoryApplicationTests`: 개편된 비서 수치 6건 반영
- `CompanyWorkforceServiceTests`: 전략재무팀 법인세 감면(`corporateTaxReductionPercent`, `corporateTaxMultiplier`) Lv.1/Lv.2 검증 추가
