# 건물주이야기 v0.5.0 검수 기록

2026-12-15 KST · `codex/economy-rebalance` · `58fd350 → c48529bcea0d32894b933808d800c19e21028172` · 검수 전용

## 1. 요약

| P0 | P1 | P2 | P3 | 판정 |
|---:|---:|---:|---:|---|
| 0 | 1 | 2 | 4 | 경매 중복 인상은 수정 후 재검증 권고. 실브라우저 판정은 보류. |

**가장 먼저 고칠 것은 경매 인상이다.** 경쟁자 최고가 75%에서 ‘76%(+1)’ 한 종류의 요청이 동시에 두 번 도착하자, 플레이어가 선택하지 않은 **81% 입찰까지** 기록됐다. 참가비는 한 번만 나갔다. 서버가 멈추거나 세이브가 손상된 사례는 없었다. 자동 테스트는 모두 통과했지만 별도의 동시 요청에서 이 현상을 재현했다.

기업 제품 개선에서는 시작 전 6개월, 시작 알림 12개월, 직후 진행판 6개월이 나왔다. 단기 사업은 제안 만료까지 남은 한 달과 실제 수행 예상 세 달을 구분하지 않았다. 아래 건수는 동일 원인의 반복 관찰을 합산한 것으로, 미검증을 통과나 결함으로 세지 않았다.

### 실행과 증거

- [프로젝트 규칙](../../AGENTS.md), [리뷰 절차](README.md), [전체](../GAMEPLAY_AND_UI_HANDOFF.md)·[현재](../../handoff-current.md) 인수인계, [v0.4.8 점검](game-audit-v0.4.8.md) 및 [수정](game-audit-v0.4.8-fixes.md) 기록을 대조했다. 인수인계는 각각 v0.4.5·v0.4.7 기준이므로 실제 동작과 현재 소스를 우선했다. 커밋 차이는 131개 파일(+21,054/−818). 설계 보류안은 구현으로 세지 않았다.
- 별도 Linux 체크아웃의 소스에서 Gradle·Node 테스트 실행. HTTP는 같은 태그의 [공식 릴리스 JAR](https://github.com/makttaeng82-gif/building-story/releases/tag/v0.5.0)로 별도 실행. SHA-256 `4d1c6ad007e10af3d8e8057ca7c2cfb3a5517418ab9cea8b4aefd127aa47c93c` 대조 완료. 브라우저로 클릭한 것과 HTTP로 받은 HTML·JSON을 구분했다.
- QA 서버는 `127.0.0.1:18080` / `qa` / `jdbc:h2:file:./build/qa-data/audit`, 저장 슬롯은 `127.0.0.1:18082` / `local-game` / `jdbc:h2:file:./build/qa-data/slots`. 사용자 세이브 DB와 8080에는 접근하지 않았다. 테스트는 별도 인메모리 H2. 두 프로필 모두 정상 종료 로그를 확인했다. 18080은 종료 뒤 연결도 되지 않았다.
- DB 위치: **이 검수용 체크아웃 기준** `build/qa-data/audit.mv.db`, `build/qa-data/slots.mv.db`. 원본 Windows 작업 폴더에 생성한 파일이 아니다. 소스·설정·기존 테스트·기존 문서 수정 및 커밋·푸시 없음. 시작 시 작업 트리 깨끗함, 종료 시 `git status --short`의 유일한 항목은 `?? docs/reviews/game-audit-v0.5.0.md`.
- **QA API로 설정**: 임시 계정 `auditco`는 현금 1조원씩 2회(설립 제안 전후), 평판 37,500, 비서 2~6의 이벤트 조건·건물·요청 단계 및 비서 6명 숙련도 30. `auditcity`는 현금·평판 경계값·입퇴거와 수리 확률, `auditlease`는 현금·평판 500·입주 0% 등, `auditperf`는 현금·평판 37,500을 설정했다. 실제 매입·계약·선물·설립·날짜 진행은 게임의 일반 명령으로 수행했다. **무지원 자연 성장으로 해금한 결과가 아니다.**
- 이하 `*.java`는 `src/main/java/com/game/buildingstory/` 아래의 해당 클래스명, 웹 파일은 `src/main/resources/static/` 또는 `src/main/resources/templates/` 아래, Java 테스트는 `src/test/java/com/game/buildingstory/` 아래다. 난수로 매물·이벤트·경쟁자가 달라지므로 날짜와 ID는 관측 예시다.

### 테스트 실행 결과

| 실행 | 통과 | 실패 | 건너뜀 | 설명 |
|---|---:|---:|---:|---|
| `.\gradlew.bat test --console=plain` | 미실행 | 미실행 | 해당 없음 | 연결된 Windows 환경이 없어서 배치 파일 자체의 결과는 없음 |
| `sh ./gradlew test --console=plain` 기본 실행 | 67 | 377 | 0 | 총 444건. 모두 같은 Mockito MockMaker 초기화 실패. 아래 펼침 목록에 실패명 전체 기록 |
| 같은 Linux 명령 + Mockito 사전 로딩 | **444** | **0** | 0 | 63개 XML, 오류 0, 실패명 없음. BUILD SUCCESSFUL 10분 5초 |
| `node --test src/test/js/*.test.mjs` | **8** | **0** | 0 | 실패명 없음. 선물·교육 폼, 금액 접미사, 알림 파서·필터 |

OpenJDK 21.0.13.1 · Gradle 8.14.5 · Node 24.24.0. 첫 실행은 Mockito가 JVM에 동적으로 연결하지 못했다(`MockitoInitializationException → ByteBuddyAgent.java:672`). 동일한 프로젝트 의존성 `mockito-core-5.17.0.jar`를 해당 프로세스의 `JAVA_TOOL_OPTIONS=-javaagent:<mockito-core-5.17.0.jar 경로>`로 미리 로드했다. 테스트 필터나 코드 변경은 없었다. 환경 실패를 게임 결함 수로 합산하지 않았다.

<details>
<summary>기본 실행의 초기화 실패 377건 이름 전체 (테스트 클래스별 · 클릭해 펼치기)</summary>

각 클래스의 공통 접두사는 <code>com.game.buildingstory.</code>이다. 인자가 없는 테스트명은 끝의 <code>()</code>만 생략했다.

**AuditPerformanceBenchmarkTests** (1건)

`measureAuditPerformanceBaseline`

**AuditV048RegressionTests** (9건)

`auditExtra_concurrentResignAndCompleteEventAreIdempotentAndPaySeveranceOnce` · `auditExtra_missingAuctionIdReturnsRedirectWithout500` · `p1_companyViewNormalDayTickUsesSoftTickWithoutFullReload` · `p1_concurrentDonationsSerializeAndKeepCashReputationAndRecordsConsistent` · `p1_expiredOfferBuyReturnsRedirectWithRefreshNoticeForCashAndLoan` · `p2_buyLimitOrderWaitsOnExhaustedLiquidityAndCancelsOnInsufficientCash` · `p2_patchNotesModalVersionMatchesAppVersionAndHelpDistinguishesCorporatePayroll` · `p2_stockOrderPreviewMatchesActualExecutionForOneShareLargeBuyAndPartialSell` · `reviewFix_nonCityViewsKeepTopBarLoanAndMonthlyRentValues`

**BuildingStoryApplicationTests** (179건)

`[1] availableCash=0` · `[1] type=STOP_LOSS, target=42300, marketPrice=37000` · `[2] availableCash=5000000` · `[2] type=TAKE_PROFIT, target=51700, marketPrice=61100` · `[3] availableCash=50000000` · `abandoningSignedWinCostsReputation` · `accumulatedExpansionRegimeRaisesActualQuarterlyRevenue` · `achievementNotificationsSkipTheBaselineAndReportARealActionOnlyOnce` · `achievementsReflectExistingRecordsWithoutChangingTheSave` · `activeAuctionStopsTickBeforeDateAdvances` · `actualQuarterSettlementPaysDividendAndAppliesExDividendPrice` · `appointedExecutivePersistsAndAppearsInStockOverview` · `assignedSecretaryAddsMonthlyReputationRecordOnFirstDay` · `auctionBidRequiresCash` · `auctionCanBeCanceled` · `auctionCityIsNullWhenEveryUnlockedCityIsFull` · `auctionCityMovesToAnotherCityWhenCurrentCityIsFull` · `auctionDisplayUsesCatalogNameBySlot` · `auctionGateIsDeferredOnNonCityView` · `auctionHistoryShowsResolvedAuctions` · `auctionOverbidCannotLowerThePrice` · `auctionPriceDoesNotApplyGovernmentPurchaseDiscount` · `auctionUsesRebalancedChanceAndOnePercentFailureDeposit` · `backgroundCityNavigationRendersEachCityWithoutRedirectingThePost` · `baselineFinancialHistoryProvidesTtmValuationWithoutChangingPlayerMoney` · `buildingCatalogRentAndCooldownBalanceAreUpdated` · `buildingImagePathUsesCityAndSlot` · `buildingPurchaseNoLongerAppliesGovernmentDiscount` · `buyingOfferDoesNotRefreshMarketBeforeRefreshDay` · `cannotAssignTwoSecretariesToSameCity` · `cashPurchaseAtExactCostShowsZeroBalanceAndSucceeds` · `chainArticlesDoNotConsumeNormalNewsSlots` · `chartNewsDetailCanReadOwnedArticleOutsideLatestFeed` · `cityNavigationAnnouncesOnlyTheFirstVisitGrant` · `cityPanelCanDisplayRentBonusAndBuildingWaitReductionText` · `cityPanelChanceTextUsesSecretaryEffectForAssignedCityOnly` · `cityShowsPurchaseAndRepaymentPreviews` · `cityViewRendersSectionsBelowMarketAfterServiceTransactionCloses` · `companyActivityIsQuietAndAppearsInTimeline` · `companyBrandCatalogCoversEveryListedStock` · `companyEventChainAdvancesAndCloses` · `companyEventChainStagesStayUnderPriceCap` · `companyHiringFailureStaysInTheDepartmentInsteadOfAToast` · `companyMilestoneBackfillsListingOnceAndProcessesLockup` · `companyNewsFrequencyStaysInTargetBand` · `companyProductsCoverEveryListedStock` · `companyViewRendersAfterCompanyContentUnlock` · `completedSecretaryTenancyDoesNotBlockSaleOrEraseProgress` · `completedSecretaryTenancyDoesNotDeferForeclosure` · `concurrentLoanRepaymentsCannotSpendTheSameCashTwice` · `confirmedCompanyNewsAffectsOnlyTargetCompanyFinanceAndPrice` · `confirmedIndustryCostNewsChangesTheNamedExpenseAndDoesNotReviseExpectedSales` · `confirmedStockIndustryNewsIsStoredAndAffectsForecastAndNextPriceUpdate` · `confirmedTariffFeedsForecastAndOnlyTheScheduledQuarter` · `contextLoads` · `currentMarketFragmentRendersOffersForPartialRefresh` · `detachedStockChartIsReadOnlyAndRefreshesWhenMarketDayChanges` · `dialogueAuctionAllowsOnlyOnePass` · `dialogueAuctionChargesParticipationFeeOnce` · `dialogueAuctionOpensWithThreeBidders` · `dialogueAuctionPlayerWinsByRaisingToTheEnd` · `dialogueAuctionPriceNeverFalls` · `dialogueAuctionRendersInCityView` · `dialogueAuctionWinIsVoidWhenCityIsFull` · `dialogueAuctionWithdrawLeavesTheBuildingToRivals` · `discountNewsRaisesRevenueButLowersExpectedProfitAndPrice` · `donationAwardsOneReputationPerThreeHundredThousandWon` · `donationPanelShowsCurrentCumulativeDonation` · `earningsSurpriseFrequencyOverTwentyYears` · `errorFiveHundredKeepsTheStatusAndShowsTheGameRecoveryPage` · `existingPartialFinancialHistoryIsBackfilledToFourQuarters` · `firstCityScreenEntryReceivesGovernmentCashGrantOnce` · `foreclosureSettlesTenantDepositBeforeRemovingBuilding` · `generalMarketPurchaseCannotExceedTwentyPercentOwnership` · `giftAffinityCanReachThirtyAndThenReturnsMaximumMessage` · `giftBalancePricesAreUpdated` · `giftCanBePurchasedBeforeOwningASecretary` · `giftItemCanBeBoughtInQuantityAndGivenByAffinityRange` · `giftPostReopensOnlyTheSecretaryNamedByTheCompletedResponse` · `giftPurchaseRejectsQuantityOutsideOneToNinetyNine` · `giftQuantityAndLuxuryCanBeBoughtWhilePausedAndAffinityUsesExperience` · `giftQuantityCannotContinuePastGiftAffinityRange` · `giftQuantityCannotExceedOwnedQuantity` · `giftRequiresMatchingAffinityRange` · `governmentCashGrantAmountsCoverEveryCity` · `importantScheduleShowsOnlyImminentLeaseAndUnfundedInterest` · `incheonAuctionAlsoUsesFullBidPrice` · `infoViewShowsCurrentGameGuides` · `legacySaveGetsTitlesWithoutPromotion` · `legacyTradeHistoryWithoutReservedOrderFlagRendersAsRegularTrade` · `listedCompaniesInitializeWithConservedShareComposition` · `listedCompanyMarketCapsStayAboveLateSeoulPersonalCapitalScale` · `loanPurchaseIsRejectedWhenAvailableLimitIsInsufficient` · `loanPurchaseUsesPropertyCashFlowInsteadOfReputationLimit` · `loanPurchaseUsesSixtyPercentLoanAndFortyPercentCash` · `loanRepaymentAtExactCashBalanceSucceeds` · `lowProficiencySecretaryAutoRepairsOnlyFirstTwoManagedBuildings` · `luxuryItemCanBeBoughtOnceAndHasFixedReputationReward` · `luxuryItemReputationUsesOnePointFivePerThreeHundredThousandWonWithFlooring` · `mainCityAndStockViewsRenderWithWonAccountAndMarketIndex` · `marketNewsAppliesForTwoOfferRefreshes` · `marketNewsIsShownInUnifiedFeedAndConsumedAfterPriceUpdate` · `missingDaejeonSecretaryIntroActivatesFromOwnedBuilding` · `monthlyAssetFlowSeparatesRealizedResultsFromMarketValuationAndPriorMonths` · `monthlyNetWorthUsesSameAssetsAndLiabilitiesAsCurrentValue` · `naturalKeyUniqueConstraintsAreCreated` · `newlyPurchasedBuildingHasNoGovernmentSupportClawback` · `npcAnnualDividendPolicyPublishesOnceAndChangesTheFollowingQuarters` · `npcCompanyAgeAdvancesAndDividendForecastMatchesStockList` · `npcCompanySystemsSkipPlayerCompany` · `offerRefreshIncludesOnlyUnlockedCitiesAndKeepsSelectedCity` · `pausedPlayerCanBuyAndSellStock` · `pausedPlayerCanRepairRepayLoanAndDonate` · `pausedStockViewStaysPausedWhileCityEventIsDeferred` · `playerCompanyAgeUsesFoundingAnniversaryNotListingDate` · `priceV2StoresConsistentOhlcAndFactorAttribution` · `productLifecycleGrowthAdjustmentFollowsStages` · `productLifecycleInitializesAndTransitions` · `productLifecycleSurvivesTwentyYears` · `proficiencyElevenSecretaryCanAutoRepairTwoBuildingsPerCooldown` · `qaCanActivateCurrentCityMarketNews` · `qaCashChangePersistsWithoutCallerTransaction` · `quarterlySettlementIsStoredOnceAndKeepsBalanceSheetBalanced` · `randomBuildingEventsAllowTwoRepairDaysPerMonth` · `reservedOrderRejectsDuplicateTypeAndAllowsAnotherType` · `reservedSellPartiallyFillsAndWaitsForLiquidityAndPrice` · `reservedSellRejectsQuantityAboveHoldings` · `saleKeepsUncoveredDepositWhenThereIsNoMortgage` · `salePreviewSeparatesValueGainFromCashAfterFeesAndDebt` · `sameDayRepairNoticeCountsOnlyRequestsStillPending` · `scheduledSpecialLeaseOfferIsNotRetriedWhenNoVacancyIsAvailable` · `secretaryAbilitySummariesShowCurrentUnlockedAbilities` · `secretaryAutoRepairAddsProficiencyExperience` · `secretaryBuildingWaitReductionAppliesToPurchaseAndSaleCooldownCity` · `secretaryGrowthCardKeepsAffinityPreviewWhenProficiencyIsMaxed` · `secretaryOneAutoRepairCostUsesAffinityDiscount` · `secretaryRentBonusAppliesOnlyToAssignedCity` · `secretaryRequestEventPaysCostAndUnlocksHire` · `secretarySalaryCannotMakeCashNegativeAndTwoMissedMonthsEndContract` · `secretarySalaryUsesCommonProgressiveCurveAndEqualMaximum` · `secretarySpecialEffectAndDefaultMoveOutChanceAreUpdated` · `secretaryTenantRentWaiverBlocksSaleAndShowsEventStatus` · `secretaryTrainingShowsPreviewAndActualProgressIncludingMaximum` · `securedLoanChargesMonthlyInterestAndResetsDelinquency` · `securedLoanDefersForeclosureWhenSecretaryEventReferencesBuilding` · `securedLoanForeclosesAfterTwoMissedInterestPayments` · `securitiesAccountAndImmediateTradeUseWonWithFee` · `securitiesWithdrawalWaitsForThePlayerLockAndReadsTheCommittedBalance` · `seoulSecretaryHireMovesResidenceToFinalBuilding` · `sharedTickAdvancesDateOnceAndUpdatesDueStockPrices` · `signingIsBlockedWhenCashIsShort` · `specialEventBypassesNormalCapButKeepsTwoYearCooldown` · `specialLeaseOfferExpiresAndSignedLeasePaysExactlyItsTerm` · `specialLeaseRiskPreviewMatchesWalkoutWithoutRevealingTheLimit` · `staleStockPriceRejectsOrderBeforeExecution` · `staleTickRequestDoesNotAdvancePlayerTwice` · `stockAccountingIncludesFeesAndAllocatesCostBasisOnPartialSale` · `stockBuyLimitPartiallyFillsAndKeepsRemainder` · `stockBuyLimitRejectsImmediateTargetAndShortCash` · `stockContentUnlocksTwoDaysAfterSeoulUnlockSchedule` · `stockFinancingOutcomePersistsAndRendersInArticleAndFeed` · `stockMarketStartsWithTwoYearsOfValidFiveDayCandles` · `stockMoneyOperationsRejectOverflowWithoutChangingBalances` · `stockNewsKeepsOneListedDividendArticleWithSeparateChartDatesAndActualExDividend` · `stockNewsReportsActualFinancialChangesWhenPendingEffectsAreCapped` · `stockOrderCannotExceedCurrentLiquidity` · `stockOrderEndpointAsksBeforeExecutingAtChangedPrice` · `stockPricePanelRendersQuoteWithoutReplacingOrderForm` · `stockPricesUpdateEveryFiveElapsedDays` · `stockProfitTextShowsPercentAndWonAmount` · `stockQuotesIncludeCompanyOverviewRecentEarningsAndValuation` · `stockTickRefreshesOnlyNewsAndChartOnNewIpoNewsWithoutPriceUpdate` · `stockTradesMoveSharesWithoutChangingIssuedShareTotal` · `stockUnlockScheduleRequiresBothLateBusanConditions` · `stockUnlockScheduleUsesLateBusanReputationAndNetWorth` · `stockViewTickDefersDueCityEventWithoutPausing` · `tickEmitsSecretaryPayrollNoticeOnlyForTheDayItAdvances` · `titleCollectionRecordsAndSelection` · `updatesSecretaryProficiencyForTestBySecretary`

**CompanyAudit1213Tests** (2건)

`p1_foundationPresetsMatchServerPolicyAndRenderTransferAndRemainingPreview` · `p2p3_ipoOfferPriceUsesExactWonAndWorkCapacityShowsPendingWhenStrategyFinanceMissing`

**CompanyBalanceSimulationTests** (3건)

`simA_minInvestmentWithSeriesFundingSurvivesInitialValley` · `simB_operationsCapacityScalesPastLargeAndGlobalThresholds` · `simC_twentyYearLongTermSurvivalWithGrowth135B`

**CompanyPolishEnhancementsTests** (20건)

`stage10_executiveSecretaryBubblesTalkAutonomousModeAndBoardDigestWork` · `stage12_ceoPhonePressInterviewChatAndApprovalsWork` · `stage13_universalPhoneAndCalendarRenderOnInitialEmptySaveAcrossAllViews` · `stage14_companyPageSqlCountStaysLowAndSoftTickPatchesCompanyLive` · `stage14b_analyticsShowsFull12MonthWindowAndFirstProfitMilestonePersists` · `stage15_longTermAccumulatedSaveKeepsSqlAndHtmlBounded` · `stage16_secretary48mGrowthCapHrRetentionRiskGuardAndUiFixes` · `stage17_globalBranchDifferentiatedEffectsMonthlyCostDeskAndAutonomousUi` · `stage18_longTermBalancePerDeptMonthlyLimitSoftCapMaintenanceDecayAndSmartAuto` · `stage1And2_quickHireDeptActionsAndExpandedDilemmasWorkEndToEnd` · `stage3_allFiveDeptActionsAndExternalEventPulseWorkSafely` · `stage4_seriesFundingPricingStrategyGuidanceMilestonesAndFieldEventsWork` · `stage5_globalBranchExpansionAndAnnualGeneralMeetingWork` · `stage6_interactiveAgmOwnershipBonusLandslideAndRejectionWork` · `stage7_strategicPositioningRivalStoryArcAndCoreInterviewWork` · `stage8_anniversaryAgmCountdownTwoRoundInterviewAndExecTabsWork` · `stage9_secretaryBubblesTransferRetirementLeaderDirectiveAgmBallotAndBondsWork` · `trackA_monthlyAnalyticsGeneratesSvgPolylinesAndWaterfallWithoutExtraSql` · `trackB1_listedBuybackAndBlockDealPreserveShareConservationAndMinOwnership` · `trackB2AndC_ceoDilemmaFlowRendersAppliesEffectsAndDefendsInvalidIds`

**domain.StockLiquidityStateTests** (1건)

`capacityRuleChangeKeepsOrdersAlreadyMadeInCurrentPeriod`

**service.AuthServiceTests** (1건)

`registerPersistsNewPlayerAfterSideJobRemoval`

**service.CompanyCustomerContractListingBenefitTests** (1건)

`newlyGeneratedLargeContractUsesListedRequirementReduction`

**service.CompanyFinanceServiceTests** (1건)

`contributionAfterListingUpdatesFounderSharesAndIssuedSharesTogether`

**service.CompanyIpoQualificationServiceTests** (4건)

`allowsApplicationOnlyWhenEveryOperationalRequirementIsMet` · `listingStartsAsPreparationRecordWithoutChangingCompanyOrStockState` · `policyCalculatesOfferingWithoutDuplicatingFormulasInCallers` · `reportsEveryUnmetConditionInsteadOfReturningOnlyTheFirstFailure`

**service.CompanyIpoServiceTests** (9건)

`applicationRejectsOfferThatWouldReducePlayerOwnershipBelowTwentyPercent` · `applicationReservesWorkChargesCostAndStoresOneListing` · `cancellationReleasesReservedWorkWithoutRefundingPreparationCost` · `cancelledListingCanRestartWithAUniqueLedgerSequence` · `listingConfirmationIssuesOnlyPublicSharesAndDepositsProceedsToCompany` · `overviewTreatsMissingStrategyFinanceDepartmentAsUnavailableCapacity` · `overviewUsesTheSamePolicyForEveryOfferOption` · `preparationBecomesReadyAfterExactlySixSuccessfulMonths` · `unmetQualificationDoesNotReserveWorkOrChargeCash`

**service.CompanyListingBenefitServiceTests** (3건)

`listedCompanyReceivesReducedBondInterest` · `listedContractBenefitOnlyReducesLargeAndStrategicRequirements` · `unlistedCompanyKeepsStandardBondInterest`

**service.CompanyMarketInfrastructureServiceTests** (8건)

`appliesCloudChangeAtNextSettlementAndUsesItsMonthlyCost` · `constructsOwnComputeNetworkInOrderAndAddsCompletedCapacityAndCost` · `initializesThreeCompetitorsAndCalculatesMonthlyMarketRevenue` · `modelDirectionChangesResultAndNextGenerationShowsItsUnlockReason` · `paidPlansRemainLockedUntilTheirGrowthStage` · `productImprovementProgressesMonthlyAppliesResultAndReleasesWorkload` · `reserveCapacityIsPrepaidAppliedImmediatelyAndExpiresAfterThirtyDays` · `starterCapacityLimitsSubscriberGrowthWithoutExceedingProcessingLimit`

**service.CompanyNewsServiceTests** (5건)

`backfillRepairsHistoricalPerformanceDateAndMergesDividendArticle` · `completedListingPublishesOneNeutralStockNewsArticle` · `dividendDecisionIsMergedIntoExistingPerformanceArticle` · `duplicateListingEventDoesNotCreateOrPublishAnotherArticle` · `ipoApplicationCreatesFinanceNewsWithoutPublishingToStockMarket`

**service.CompanySettlementServiceTests** (40건)

`activeExternalEventsApplyOnlyDuringTheirStoredMarketMonthRange` · `aggressiveInvestmentSurvivesOneHundredTwentyMonthsWithInfrastructureTransition` · `balancedCapacityDecisionsSurviveSeventyTwoMonthsUsingActualCompanyServices` · `balancedDecisionsSurviveFortyEightMonthsUsingActualCompanyServices` · `budgetPoliciesChangeMonthlyCostsAndDevelopmentProgress` · `cashDepletionFailsEveryBuildingCustomerContract` · `cashShortageSuspendsCompanyAndSufficientContributionResumesIt` · `companyMonthlySettlementIncludesSecretaryPayroll` · `companyPageReadDoesNotBackfillOrWriteNews` · `companyPostCommandsBindParametersAndChangeState` · `completedShortTermBusinessUnlocksTrialCustomerContractLifecycle` · `contributionBelowOneShareLeavesPersonalAndCompanyBalancesUnchanged` · `defaultedBondPrincipalIsCountedOnceInValuationDebt` · `duplicateFundingPostIsAppliedOnlyOnce` · `eligibleCompanyCompletesIpoAndRendersBothScreens` · `essentialMonthlyCostIncludesBondInterestAndActiveContractMaintenance` · `governanceReducesCompanyWorkSlotsByOwnershipBand` · `growthStageProvidesThreeMajorWorkSlots` · `growthStageRequiresTwoLatestQualifiedQuarterEnds` · `importantScheduleLinksToBudgetWhenRecentLossExceedsCashNearSettlement` · `importantScheduleShowsActionableItemsAcrossViewsAndHidesCompletedOnes` · `initialProductStateHasDesignedFourPercentMonthlyIncidentProbability` · `launchedCompanyPageRendersAfterServiceTransactionsClose` · `managementReportsKeepEightDetailedQuartersAndAggregateOlderOnesByYear` · `managementReportsKeepPartialOrUnreadOlderQuartersDetailed` · `matureProfitableCompanyKeepsQualityBasedRevenueMultipleWhenGrowthSlows` · `naturalGrowthReportsWhenEveryIpoRequirementBecomesReachable` · `ordinaryBondMaturityRequiresFinalInterestAndPrincipal` · `playerContributionWithLegacyExternalSharesIssuesPlayerShares` · `productImprovementReturnsGuidanceWhenCompanyWorkSlotsAreFull` · `publishesQuarterlyPerformanceWhenCashRunsOutAtQuarterClose` · `quarterlyTaxDeductsCurrentAndPreviousBondInterest` · `quarterlyValuationSupportsDividendAndBondLimitWhileExternalInvestmentIsBlocked` · `resumingCompanyKeepsOperatingAndBondArrearsInSeparateCashFlows` · `settlesEachMonthOnceAndBuildsQuarterFromThreeActualMonths` · `shortTermBusinessMovesFromGuaranteedOfferToThreeMonthRevenue` · `strategyFinanceDepartmentControlsExternalEventAnalysisPrecision` · `strategyFinanceSecretaryNarrowsActualSettlementForecastRange` · `suspendedCompanyRejectsCloudPlanPostWithoutChangingPlan` · `suspendedMonthDoesNotBreakQuarterLedgerOrReportBreakdown`

**service.CompanyTutorialServiceTests** (2건)

`hiresFoundingTeamDevelopsForFourMonthsAndLaunchesProduct` · `rejectsTeamWithoutRequiredDepartmentMix`

**service.CompanyWorkforceServiceTests** (22건)

`accumulatesGeneralAttritionWithoutCreatingIndividualEmployeeRecords` · `appliesApprovedHeadcountHiringDelayFeeAndFirstMonthAdaptation` · `appointsOnlyQualifiedGradeFiveEmployeeAndAppliesLeaderBonuses` · `buildsOrganizationSystemAndAutomaticallyFillsApprovedHeadcount` · `calculatesBaseWorkloadAndEnforcesDepartmentMajorWorkLimits` · `calculatesDepartmentExpertiseCapacityPayrollAndMonthlyGrowth` · `companySecretariesGainSeparateCareerAndApplyPassiveEffects` · `departmentWithoutProcessingCapacityHasNoWorkSlotAndShowsUnavailable` · `enforcesExternalRecruiterOrganizationAndMonthlyLimits` · `enterpriseOrganizationUpgradeUsesHrAndStrategyWorkSlots` · `hiresCoreTalentAfterOneMonthWithoutPayingSalaryDuringWait` · `hrAvailableCapacityLimitsMonthlyGeneralHiring` · `hrExpertiseImprovesGeneralSkillAndReducesGeneralAttrition` · `hrSecretaryIncreasesActualCoreEmployeeMonthlyExperience` · `professionalTrainingTemporarilyRemovesContributionAndGrantsExperience` · `redistributesMajorWorkWhenReservedWorkExceedsCurrentDepartmentCapacity` · `retentionAgreementPaysBonusRaisesSalaryAndClearsNotice` · `suspendedCompanyCannotEstablishDepartmentOrStartOrganizationUpgrade` · `suspendedCompanyRejectsOrganizationMutations` · `unlocksLateCoreTalentWithoutChangingFoundingResumes` · `unlocksSupportDepartmentsOnlyAfterTheirDefinedConditions` · `unusedApprovedHeadcountDoesNotBlockCoreTalentHiring`

**service.NpcCompanyListingServiceIntegrationTests** (6건)

`allSixteenCandidatesListOnceDuringTheLongRun` · `firstCandidateAnnouncementCreatesFinancialHistoryWithoutListingTheStock` · `npcListingJoinsIndexAfterTwoActualPostListingQuarters` · `quoteListKeepsThePreviousMarketCandleWhenAnotherStockListsBetweenUpdates` · `solidCellWithTakeProfitOrderCanBeReopenedAndSwitched` · `subscriptionReservesCashAndListingAllocatesSharesThenRefundsTheRemainder`

**service.NpcDividendPolicyTests** (2건)

`annualReviewKeepsTheBaseIdentityAndChangesOneStepOnlyAfterFourActualQuarters` · `historySeparatesPartialYearsQuarterlyChangesAndPolicyChanges`

**service.PlayerCompanyServiceTests** (5건)

`duplicateSubmissionAndInvalidInvestmentDoNotChargeCashAgain` · `establishesCompanyAtomicallyWithoutDevelopmentOnlyReadinessConditions` · `pausedPlayerCanEstablishCompany` · `rejectsFoundationWhenSecretaryOrActiveManagerRequirementIsMissing` · `unlocksCompanyPreparationOnlyAfterFinalSeoulBuildingProposalIsAccepted`

**service.PlayerCompanyStockDividendServiceTests** (2건)

`listedCompanyDividendAppliesPerShareExDividendPrice` · `unlistedCompanyDividendDoesNotChangeStockPrice`

**service.PlayerCompanyStockNewsBridgeServiceTests** (4건)

`duplicateCompanyEventIsNotPublishedTwice` · `listedCompanyNewsIsPublishedOnceWithPlayerStockKey` · `publishedArticleReceivesDividendUpdateWithoutBeingDuplicated` · `unlistedCompanyNewsIsNotPublishedToStockMarket`

**service.PropertyManagementServiceTests** (4건)

`handoffRequiresCompanyPreparationAndFullyGrownAssignedSecretary` · `hiresOnlyOnePropertyManagerPerCity` · `repairsOldestRequestFirstAndPreventsSecretaryFallback` · `salarySettlementSuspendsAndRecoversEveryManagerTogether`

**service.SecretaryOperationsServiceTests** (1건)

`unsupportedSecretaryEffectKeepsCatalogSummary`

**service.StockChartDataServiceTests** (2건)

`actualMarketIndexHistoryOverridesSyntheticComparisonValue` · `chartNewsUsesChartRangeInsteadOfLatestFeedLimit`

**service.StockCompanyNewsBalanceTests** (1건)

`pairedNewsScenariosKeepQuarterlyFinancesBalancedWithoutAmplifyingAverageMoves`

**service.StockCompanyNewsOutcomeTests** (9건)

`[1] roll=9, outcome=FINANCING_PARTIAL, price=-115, netCash=+0.95%, debt=+2.00%` · `[2] roll=10, outcome=FINANCING_SECURED, price=-35, netCash=+3.95%, debt=+4.35%` · `[3] roll=64, outcome=FINANCING_SECURED, price=-35, netCash=+3.95%, debt=+4.35%` · `[4] roll=65, outcome=FINANCING_DEFERRED, price=25, netCash=, debt=` · `financingSplitKeepsAveragePriceAndFinancialEffectsCloseToPreviousPolicy` · `outcomeSplitKeepsConfirmationRatesAndAverageFollowUpPricePressureClose` · `reducedContractEndsPriorPressureAndReportsLowerPriceOutlookWithPositiveRevenueEffect` · `retiredDefinitionsAreOnlyAvailableForSavedArticles` · `severeIncidentPublishesRecoveryWithoutApplyingSecondFinancialEffect`

**service.StockFinancialDataServiceTests** (5건)

`dividendDecidedOnListingDayIsIncludedOnlyWhenItWasDecidedAfterListing` · `growingResultsStillCreateNegativeImpactWhenTheyMissPriorRunRate` · `listingQuarterFairValueIncludesIpoProceeds` · `newQuarterImpactIsConsumedOnlyOnce` · `playerCompanySnapshotUsesActualQuarterAndValuation`

**service.StockIndustryCostNewsTests** (6건)

`[1] key=manufacturing-import-parts-tariff, roll=10, cost=40, pressure=10` · `[2] key=manufacturing-import-parts-tariff, roll=10, cost=65, pressure=-15` · `[3] key=manufacturing-import-parts-tariff, roll=10, cost=50, pressure=0` · `[4] key=manufacturing-import-parts-tariff, roll=90, cost=null, pressure=50` · `[5] key=food-ingredient-sourcing, roll=10, cost=-50, pressure=10` · `reviewSpanningAQuarterBoundaryDoesNotScheduleRetroactiveCosts`

**service.StockMarketIndexConstituentServiceTests** (1건)

`playerCompanyJoinsAfterTwoPostListingQuarterlyReports`

**service.StockMarketIndexServiceTests** (2건)

`firstIndexUsesCurrentConstituents` · `indexSummaryWithoutHistoryReportsCurrentConstituentCount`

**service.StockOwnerRiskResolutionTests** (3건)

`[1] confirmationRoll=99, severityRoll=99, priceImpact=175, revenueImpact=0, replacesChiefExecutive=false` · `[2] confirmationRoll=0, severityRoll=15, priceImpact=-175, revenueImpact=-180, replacesChiefExecutive=false` · `[3] confirmationRoll=0, severityRoll=14, priceImpact=-900, revenueImpact=-350, replacesChiefExecutive=true`

**service.StockRiskProfileServiceTests** (3건)

`indebtedLossMakingNpcCompanyBecomesMoreVolatile` · `newlyListedPlayerCompanyHasHigherPriceSensitivity` · `suspendedCompanyRiskIsCappedAtConfiguredMaximum`

**service.StockUniverseServiceTests** (1건)

`addsPlayerCompanyOnlyAfterListingIsComplete`

**web.CharacterSettingsTests** (3건)

`firstLoginOffersTwoModesAndAutomaticKeepsExistingProfiles` · `manualSettingsRenderAndPicturesBelongToOneSave` · `rejectsNamesAndOccupationsOutsideTheAllowedLengths`

**web.CompanyControllerTests** (5건)

`bondCommandBindsInputAndBlocksImmediateDuplicateSubmission` · `companyCommandRequiresAuthenticatedSession` · `coreTalentCommandBindsCandidateKey` · `newsReadCommandReturnsJsonResult` · `projectRiskCommandBindsEnumAndIdentifier`

**web.CompanyReportingModelAssemblerTests** (1건)

`visibleNewsIsCappedEvenWhenAllOldArticlesAreUnread`

</details>

## 2. 영역별 체크리스트

**확인**은 기재한 경로와 조건에서만, **결함**은 3절의 재현 건, **미검증**은 괄호 또는 근거 열의 사유를 뜻한다. 요청 한 줄에 실측과 미검증이 섞이면 나누어 표시했다. HTTP 302만으로 성공을 판정하지 않고 후속 잔액·알림·화면 또는 저장 데이터를 확인했다.

### 2.1 공통

| 항목 | 판정 | 근거·관찰 |
|---|---|---|
| 가입·로그인 경계 | 확인 | ID 2·20자와 비밀번호 4자 가입 후 재로그인 성공. ID 1·21자 또는 비밀번호 3자는 가입·로그인 모두 302로 로그인 화면 복귀. |
| 인물 설정·스토리 | 확인 | 첫 접속 → 인물 자동 설정 → 스토리 완료 → 도시. 수동 입력 이름/직업 2/2, 5/7 저장. 1/2, 6/2, 2/1, 2/8은 편집으로 복귀하고 직전 값 유지. |
| 튜토리얼·첫 가이드·스포트라이트·도움말 다시 보기 | 미검증 | `/info` 200, 도움말·초기 안내 렌더링 테스트 및 기업 튜토리얼 진행은 확인. 브라우저의 첫 노출·재생·다시 보기 클릭 불가. |
| 일시정지·서버 모달 | 확인 | 6일 일시정지 후 tick도 6일, 해제 후 7일. 39일 경매가 열린 채 도시 tick은 39일 유지. |
| 1·2배속과 클라이언트 모달별 시간 정지 | 미검증 | 1x/2x 버튼, `app.js:48–50,4031–4058`의 시간 간격 분기 확인. 실제 속도 및 대화상자별 시계는 브라우저 미접속. |
| 날짜 경계 입력·스크롤·선택: 도시 / 주식 / 기업 | 미검증 | 세 화면 모두 실브라우저 미접속. 주식 주문 영역 보존 서버 테스트, 기업 일반일 부분 갱신 확인. 스크롤과 초안 코드 `app.js:495–510,908–923,2720–2726,3177–3387`만으로 입력 보존을 단정하지 않았다. |
| 잠긴 화면 단축키 | 미검증 | `navigation-shortcuts.js:601–615` 잠금 검사와 `GameController.java:136–140` 미해금 시 도시 선택 확인. 키 입력 자체는 미실측. |
| 독립 테마·설정 영속성 | 미검증 | `app.js:126–195` 도시·주식·기업별 저장 분기는 있으나 실제 토글과 재실행 미검증. |
| 토스트·알림과 업적 구분 | 확인 | Node 중요·직접 설정 및 예약 다건 묶음 통과. `achievementNotificationsSkipTheBaselineAndReportARealActionOnlyOnce`도 통과. 실제 애니메이션은 제외. |
| 버전과 패치노트 | 확인 | 도시·주식·기업 HTML `data-game-version="0.5.0"`, `game-version.properties:1`, `patch-notes-modal.js:8`의 v0.5.0 일치. `app.js:15` import 쿼리가 구버전이어도 구버전이 표시됐다는 증거는 아니다. |
| 저장 슬롯·재접속 | 확인 | 전용 local-game 서버에서 슬롯 두 개 생성 → 종료·재시작 → 각각 이어하기. ‘슬롯하나’ 2일 31,700,000원, ‘슬롯둘’ 1일 32,000,000원 그대로. QA 계정도 세션 재로그인 후 기업·현금 유지. |

### 2.2 부동산

| 항목 | 판정 | 근거·관찰 |
|---|---|---|
| 현금·대출 매입, 매각 손익·수령액 | 확인 | 청주 아파트 234,000,000원+1.5% 비용으로 237,510,000원 차감. 오피스텔 매입가 73,500,000원·대출 56,000,000원, 잔액 1,013,825,887,500원으로 미리보기와 일치. 39일 상환 후 매각 시 평가손익 −3,374,000원, 105% 평가로 실수령 72,895,977원. |
| 수리·리모델링·월세·보증금 | 확인 | 월세 +5%와 반전세형 선택 → 14일 입주 보증금 +39,000,000원. 25일 수리 대기 후 39일 수리비 260,000원. 369일 리모델링 33,390,000원 차감, Lv.1 시세·월세 +5% 안내와 재사용 D-365. |
| 만료 매물 | 확인 | 1일 매물을 6일에 현금·대출로 다시 요청. 각각 302와 갱신 안내, 잔액 32,000,000원 유지. 회귀 테스트에서 소유·대출도 불변. |
| 경매 입찰·중복 | 결함 | P1-01. 같은 화면의 인상 명령이 두 라운드에 적용됐다. |
| 경매 낙찰·포기·취소 | 확인 | 인천 87% 낙찰 후 서명에서 6,167,751,030원 차감, 결과 화면 낙찰 성공. 별도 서울 경매 포기 후 경쟁자 86% 낙찰. `auctionCanBeCanceled`, `abandoningSignedWinCostsReputation` 통과. |
| 경매 카운트다운 만료 | 미검증 | 신규 경매는 대화형으로 실시간 만료가 없음(`AuctionService.java:159–183,837–844`). 타이머가 있는 구형 경매 세이브는 사용하지 않음. |
| 도시 해금 조건 | 확인 | **QA API로 설정**. 청주 시작 → 세종 375 → 대전 1,725 → 부산 4,500 → 인천 10,125 → 서울 19,500. 각 임계값 −1에서 ‘아직 해금되지 않은 도시’와 기존 매물판, 정확한 값에서 도시 변경·최초 지원금 확인. 세종 2호의 퇴사 조건은 도시 자체와 다름. |
| 부동산 뉴스·LIVE·매물판 | 확인 | 2일 tick과 도시 HTML 속보 2개·갱신 표기 3개 모두 1월 6일 D-4. 인천 −16.4%, 서울 −13.8% 이벤트 수신. 부분 갱신 직후 픽셀은 미실측. |
| 특수임대·위험·위약금 | 확인 | `auditlease` 38일 율량동 소형 아파트, 111%·6개월 제안(D-15) → 114%·6개월 역제안: 위험 UNCERTAIN → ACCEPTED, 서명. 월 1,928,538원 × 6 ÷ 2 = 위약금 5,785,614원. 매각 95% 실수령 126,608,571원과 자산 흐름 일치. 즉시 결렬 위험은 기존 `specialLeaseRiskPreviewMatchesWalkoutWithoutRevealingTheLimit` 통과. |
| 역제안 3회 한도 | 미검증 | 최초 3/3회, 첫 제안 타결 후 종료. `SpecialLeaseService.java:201–213`의 상한 검사는 있으나 연속 미합의 3회 후 재요청은 미실측. |
| 특수임대 대사 | 결함 | P3-04. 이름 뒤 조사가 어긋난 사례. |
| 재개발·월말·이자·상환·자산 흐름 | 확인 | 121일 ‘가경동 21평형 아파트 재개발 추진위 구성 (+10%)’과 5월 1일 월간 정산 동시 발생. 대출 월 이자 224,000원, 상환 차감 56,000,000원. `securedLoanChargesMonthlyInterestAndResetsDelinquency`, `monthlyAssetFlowSeparatesRealizedResultsFromMarketValuationAndPriorMonths` 통과. 후속 재개발 전 분기는 제외. |

### 2.3 비서·상점

| 항목 | 판정 | 근거·관찰 |
|---|---|---|
| 고용·배치·해제·급여 | 확인 | 6명 고용, 청주 배치·해제 및 6개 도시 관리직원 인계. 개인/설립 준비는 15일, 운영 법인은 1일 정산. 개인 2개월 체불 시 계약 종료와 법인 월정산 급여는 `BuildingStoryApplicationTests`·`CompanySettlementServiceTests` 통과. |
| 직접 해고·법인 장기 체불 | 미검증 | `GameController.java:817–825`는 제안 닫기이지 고용 해지가 아니다. 임의 해고 동작은 못 찾았고 법인 2개월 연속 체불은 직접 재현하지 않음. `SecretaryOperationsService.java:347–416`에서 개인 계약 종료와 법인 효과 정지 구분. |
| 교육·선물·호감도 | 확인 | 설아름 교육 680,000원 차감, 숙련 경험치 0→2/3. **숙련도 30은 QA API로 설정.** 1인당 원두 75·만년필 75·향수 100·보석 125·인센티브 118개를 구매·전달(99개 이하 분할), 여섯 명 모두 호감도 1→11→16→21→26→30. |
| 세입자 사연 6종 | 확인 | 청주 60일 월세 감면 후 고용. **2~6번 진입은 QA API로 설정** 후 세종 피해 보상 1억, 대전 견습 30일, 부산 위약금 30억, 인천 투자 120억, 서울 거주환경 마련 처리. 183일 견습 신청 → 213일 고용 가능. 자연 발생 조건 전체 검증은 아님. |
| 동시 기부·명품·선물 | 확인 | 동일 임시 계정에서 항목별 두 요청, 전부 302. 기부 30만원×2로 32,000,000→31,400,000원, 자전거 중복은 1개만 차감해 31,100,000원, 원두 두 건은 2개분 차감해 30,800,000원. |

### 2.4 주식

| 항목 | 판정 | 근거·관찰 |
|---|---|---|
| 입출금·시장가·최대·전량 | 확인 | 100,000,000,000원 입금, 100,000원 출금. 별도 최대 매수 시 예수금 99,544,981,139→21,451,501,439원, 전량 매도 뒤 99,077,821,739원. 보유 10주 동시 매도는 한 번만 성공. |
| 수수료율 | 결함 | P3-01은 문서 예시 오류. 현재 프런트·서버·도움말은 매수와 매도 각각 **거래대금 × 0.003(0.3%), 원 단위 올림**. 지시서의 0.0025는 현재 `app.js` 값이 아니고 0.5%도 현행 매매 기준이 아니다. |
| 서버 예상과 체결 | 확인 | 바이트코어 현재가 82,000원, 매수 900,000주. 평균 84,189원, 거래대금 75,770,100,000원, 수수료 227,310,300원, 예상 정산 75,997,410,300원. 이후 1주·300,000주·599,999주 매도 예상 수령 88,294원·25,906,845,600원·49,635,562,273원. 입금−매수+세 매도−출금 = 99,544,985,867원으로 실제 `securitiesCashRaw`와 0원 차이. 1주·대량·부분 매도 개별 대조는 `AuditV048RegressionTests:201`. |
| 예약 등록·취소·부분체결·유동성 부족·예수금 부족 | 확인 | 저점 매수 10주/10,000원 등록 후 취소, 주문 행 소멸. `stockBuyLimitPartiallyFillsAndKeepsRemainder`, `reservedSellPartiallyFillsAndWaitsForLiquidityAndPrice`, `AuditV048RegressionTests:248` 통과. 유동성 소진 대기와 예수금 부족 취소를 구분. |
| 차트·별도 창·뉴스·공모주·배당 | 확인 | `/stocks/chart-window` 200. 별도 차트 읽기 전용·시장일 갱신, 차트 연결 기사, 시장·업종·기업 뉴스, 실제 분기 배당·배당락 및 `subscriptionReservesCashAndListingAllocatesSharesThenRefundsTheRemainder` 통과. |
| 빠른 금액·화면 예상액·차트 기간/이평·거래 필터 조작 | 미검증 | 입출금 빠른 버튼 10개와 전체/매수/매도/배당/청약 5개 필터는 HTML에 존재. 화면 내 JS 반영·차트 팝업 및 필터 조작은 브라우저 접근 차단. |

### 2.5 기업

| 항목 | 판정 | 근거·관찰 |
|---|---|---|
| 설립 중 날짜 전환 | 미검증 | 일반일 182→183일 서버의 새로고침 사유 없음, 기존 soft-tick 테스트 통과. 브라우저에서 회사명·서비스명·출자금·체크박스가 1/2배속·월초에도 유지되는지는 미실측. |
| 설립·인계 | 확인 | 서울 4호를 1일에 매입. 181일 퇴사·퇴직금 이벤트 후 182일에 제안. 6명 숙련도·호감도 30, 6개 도시 인계, 3/3 상태에서 `TestCompany` 8,000억원 출자. 법인 교육비 3억원 차감 후 법인현금 7,997억원. |
| 부서·인력·교육·유지·조직 | 확인 | 창업팀 핵심 6명·일반 18명, 전문 연수 3개월 108,000,000원, 부서 업무 500,000,000원 차감. `CompanyWorkforceServiceTests`에서 유지 계약·입사 지연·조직 업그레이드·월 한도 통과. |
| 출시 및 즉시 증원 표기 | 결함 | P3-02, P3-03. 출시 버튼에 기본 서비스명 잔존. 증원 승인과 실제 배치 시점을 문구상 구분할 필요가 있다. |
| 제품 개선·단기 사업·중요 명령 요약 | 결함 | P2-01, P2-02. 두 건 모두 **서버 HTML의 확인창 입력값과 처리 직후 응답**을 비교했다. 실제 모달 클릭이나 렌더링을 봤다는 의미가 아니다. |
| 고객 계약·장애 대응 | 확인 | `completedShortTermBusinessUnlocksTrialCustomerContractLifecycle` 및 `CompanyCustomerContractTests`의 지연·환불·SLA 위반, `CompanyServiceIncidentTests`의 중대 장애 대응 선택·치명 장애 월 비용 통과. |
| 인프라·컴퓨팅·클라우드 | 확인 | 성장 요금제(월 135억원)는 즉시 차감 없이 다음 정산 예약. 소형 연산망 착공 300억원·2개월·월 18억원 표시, 법인현금 7,499억7,300만원→7,199억7,300만원. 429일 완공 기사 확인. 월 비용 적용은 `CompanyMarketInfrastructureServiceTests` 통과. |
| 투자 라운드·회사채·월 정산·분기 보고 | 확인 | `CompanyPolishEnhancementsTests` stage4·9, `CompanySettlementServiceTests` 월 1회 정산·분기 구성·채권 이자·만기·부도 항목 통과. 524일 기업 화면에서 2년 2분기 영업손익 −347억9,511만원, 현금증감 −647억9,511만원 확인. |
| 플레이어 IPO 자격·상장 후 연동 | 확인 | `CompanyIpoQualificationServiceTests`, `naturalGrowthReportsWhenEveryIpoRequirementBecomesReachable`, `eligibleCompanyCompletesIpoAndRendersBothScreens` 통과. 임시 계정에서 직접 상장한 결과는 아니다. |
| CEO 스마트폰 | 확인 | 커밋 차이의 `CompanyPhoneService.java`, `main-phone.html`, `phone.css`, `app.js` 대조. 524일 도시·주식·기업 모두 CEO 폰 및 앱 영역 8개 렌더링. 홈·대화·결재·알림·인터뷰 등 stage12/13 테스트 통과. 조작 자체는 미검증. |
| 장기 밸런스 | 확인 | stage14~18의 회사 화면·장기 저장량·비서 48개월 상한·지사 비용·부서 업무 월 한도와 유지보수 등 통과. `CompanyBalanceSimulationTests`의 최소 출자+시리즈 A/B 12개월 말 잔액 138,502,789,210원. 성장 요금제·인력 보강 등 선택한 **240개월 시뮬레이션**의 최저 현금 758,707,018,325원·종료 현금 1,698,455,895,969원·유료 783,369명·운영중단 false. 전 전략의 밸런스를 보장하지 않음. |

### 2.6 데이터 무결성·부하

| 항목 | 판정 | 근거·관찰 |
|---|---|---|
| 중복 매입·매도·기업 설립 | 확인 | 서울 4호 매입 2×302, 189,805,000,000원 한 번 차감 후 구매 쿨타임 D-185. 청주 오피스텔 판매 2×302, 한 건만 72,895,977원 입금, 다른 건 ‘잘못된 건물’. 보유 주식 10주 전량 매도 두 건은 200 SUCCESS/200 FAILED(보유 0). 기업 설립 두 건은 2×302, 1,670,223,303,815→870,223,303,815원, 두 번째 결과 ‘이미 설립된 기업이 있음’. |
| 동시 입찰 | 결함 | P1-01. 잠금은 참가비 중복 차감을 막았지만 같은 화면에서 발생한 인상이 다른 라운드로 넘어갔다. |
| tick 중복·예상일 불일치 | 확인 | 1일에 같은 `expectedElapsedDays=1` 두 건 모두 HTTP 200·결과 2일. 동일한 과거 일자로 다시 요청해도 2일. `GameService.java:148–176`의 쓰기 잠금·비교 후 진행. |
| 없는 ID·음수·수량 초과 표본 | 확인 | 매각 뒤 같은 건물 미리보기 404. 만료 매물 302. 없는 경매 회귀 테스트 302. 주식 −1주 매수, 보유량 초과 매도는 HTTP 200·FAILED. 선물 0·100개 거부 테스트 통과. 해당 표본은 500 없음. |
| 타 계정 자원·모든 잘못된 ID | 미검증 | 다른 계정 대상으로 동작을 시도하지 않음. 건물·경매·주문 소유자 검사와 인물 사진 저장별 분리 테스트만 대조. `ShopService.java:118–160` 일부 없는 키에서 예외 가능성은 **미실측**으로, HTTP 500을 관찰한 것으로 세지 않았다. |
| 임시 계정 365일 이상 | 확인 | `auditco` 1→524일(523일 경과), `auditcity` 1→369일. 도시·주식·기업 화면 기준으로 예상일을 맞춰 tick, 이벤트·경매 정지 시 해소 후 재개. 장기 계정 둘 모두 연도 변경 성공. QA 및 슬롯 서버 로그에서 ERROR·Exception·Caused by 검색 0건. |
| SQL·응답 시간 | 확인 | 5절. 실서버 HTTP와 인메모리 반복 벤치마크 분리. |

### 2.7 브라우저

| 항목 | 판정 | 근거·관찰 |
|---|---|---|
| Chrome 1264×749 레이아웃·잘림·겹침 | 미검증 | 브라우저에서 격리 주소 접속 시 `net::ERR_BLOCKED_BY_CLIENT`. 서버를 외부에 공개하지 않았다. |
| 라이트·다크 대비, 조·억·만 가독성 | 미검증 | HTML·Node 금액 표기 검사는 통과했으나 실제 뷰포트에서 색 대비·줄바꿈은 확인 못 함. |
| 콘솔 오류·경고 | 미검증 | 게임 화면의 브라우저 콘솔 미확보. 서버 로그와 JS 단위 테스트를 콘솔 결과로 대체하지 않았다. |

## 3. 결함

| 우선순위 | 재현과 관찰 | 코드 위치와 수정 완료 기준 |
|---|---|---|
| **P1-01 경매 인상 중복** | `auditcity` 39일, 인천 송도 물류센터 시세 6,984,600,000원, 1라운드 최고가 75%. 동일 세션에서 화면의 ‘시장가 76%(+1)’ 폼 두 건을 동시에 제출(`POST /auctions/5/raise`, `increment=1`). 기대: 한 화면이 승인한 76% 한 번, 초과 인상 없음. 실제: 둘 다 302. 대화 기록 **나 76% → 경쟁자 78%, 80% → 나 81%(5,657,526,000원) → 경쟁자 83%**, 3라운드 도달. 현금 1,013,870,181,250→1,013,855,513,590원, 참가비 14,667,660원 1회. 낙찰 대금 이중 차감은 없었다. | `main-modals.html:219–223` 인상폭만 전송, `GameController.java:746–753`, `AuctionService.java:243–268,280–304` 잠금 후 현재가에 가산하고 경쟁자 턴 진행. **추정**: 두 번째 요청이 같은 라운드에서 왔는지 식별하지 못한다. 기준 라운드·표시가 또는 요청 식별자를 검증해 중복을 무효화한다. 경쟁자가 재인상하는 조건에서 동시 두 건·지연 재전송 모두 플레이어 기록 1회, 참가비 1회, 다음 화면의 명시적 입찰만 추가 허용. |
| **P2-01 제품 개선 기간·작업량 불일치** | `auditco` 214일 회사명 TestCompany, 서비스 테스트플랫폼, 8천억원, 핵심 `dev-01/02/03, sales-01, ops-01/02`. 4개월 개발 후 366일 출시. 김도윤 연수, 기술부채 스프린트, 성장 클라우드 예약, 소형 연산망 착공 뒤 같은 날 추론 모델 고도화(`MODEL_REFINEMENT`, `BALANCED`). 기대: 동일 조직 조건에서 세 예상값 일치. 실제: HTML 작업량 300·`data-company-period=6개월`, POST 302 후 시작 알림 **예상 12개월**, 바로 받은 진행판 **6개월 후·0/288**. | `CompanyPageModelAssembler.java:1183–1193,1199–1221`, `CompanyProductProjectService.java:101–114,124–132`, `main-company-panel.html:1387–1411`, `app.js:3424–3427`. 제안은 기본 작업량, 착수는 보정 작업량·실효 처리량, 진행판은 배정치 사용. 동일한 업무 부하·연수·비서·개발비 조건으로 하나의 산식을 공유해 기간 및 총작업량을 일치시킨다. 이후 인력·정책 변경에 따른 재추정과 구분. |
| **P2-02 단기 사업 만료·지출 시점 오안내** | `auditco` 429일, 영업마케팅팀 ‘기간 한정 AI 자동화 모듈’ 작업량 95 수락. 기대: 제안 유효기간과 수행 기간 분리, 즉시/월 지출과 수익 구분. 실제: 확인창에 공급된 ‘예상 기간’은 **1개월 남음**, ‘즉시 비용’은 **−7억4,206만원**, ‘월 비용’은 완료 시 매출 +20억6,127만원. `projectId=1` 제출 302 후 **예상 3개월**, 이번 달 비용 2억4,735만원. 법인현금 표기는 직전과 동일한 6,675억3,468만원. | `main-company-panel.html:1464–1478`, `main-company-reporting.html:206–208`, `app.js:3424–3453`, `CompanyPageModelAssembler.java:1354–1363`, `CompanyShortTermProjectService.java:96–107,170–175`, `CompanyShortTermProject.java:104–133`. 제안 만료와 총비용이 예상 기간·즉시 비용에 연결됐다. 수락 시 예상 개월·월별 수행비·총액·완료 후 분할 매출을 따로 표시하고 첫 정산과 대조한다. |
| **P3-01 수수료 문서** | 계정 불필요. 현재 서비스 설명의 예시·본문·코드는 같은 요율이어야 한다. `docs/service-logic/StockService.md:38`은 0.0025(0.25%), 41행은 0.3%. 실거래는 0.3%다. | `app.js:51,1356`, `stock-enhancements.js:34,84`, `StockService.java:54,1125`, `info.html:434`, `help-stock-extra.html:21–22`. 문서 예시도 0.003·올림으로 맞추고 88,560원 매도 수수료 266원을 대조한다. |
| **P3-02 출시 버튼명** | 위 회사의 서비스명을 ‘테스트플랫폼’으로 지정해 4개월 개발 후 출시 검토. 서비스명이 반영돼야 하나 버튼은 ‘인공지능 AI 플랫폼 정식 출시’, POST 302 후 알림은 ‘테스트플랫폼 정식 출시 완료’. | `main-company-panel.html:27,174`. 기본 서비스명 고정 문구 대신 현재 서비스명 또는 중립적인 ‘정식 출시’를 사용하고 기본·변경 이름 모두 확인. |
| **P3-03 채용과 배치 시점 문구** | 출시일 AI개발팀 8명, 1명 ‘즉시 채용’. 즉시 승인과 다음 달 합류가 분명해야 한다. 실제 POST 302 후 채용비 7,920,000원 차감, ‘다음 월 정산 입사’, 현황 **8명 (+1)**. 이후 429일 9명. 현황판에도 ‘+6명 즉시 증원’이라는 문구가 있다. 세부 안내는 정확하고 인원 계산 오류는 아니다. | `main-company-panel.html:551–557,668–679,702`, `CompanyWorkforceService.java:535–543`. ‘채용 승인 · 다음 달 입사’ 등으로 버튼과 안내를 일치시켜 비용 차감과 처리능력 증가 시점을 구분한다. |
| **P3-04 임대 대사 조사** | `auditlease` 38일 임대 제안 HTML(200), 성장 스타트업 합숙·넥스트웨이브 랩스. ‘율량동 소형 아파트가 딱입니다’가 자연스러우나 ‘율량동 소형 아파트이 딱입니다’로 응답. 대사는 난수 선택. | `SpecialLeaseService.java:750` 건물명 뒤 ‘이’ 고정. 받침에 따라 조사 처리 또는 중립 문장으로 바꾸고 아파트·오피스텔 두 사례 확인. |

## 4. v0.4.8 재확인

기준: [점검 1~3절](game-audit-v0.4.8.md), [후속 조치](game-audit-v0.4.8-fixes.md). 이전 P1 3건과 P2 5건을 각각 대조했다. 아래는 이전 결함의 상태이며 현행 결함 건수와 중복 합산하지 않는다.

| 이전 등급·항목 | 현행 결과 | 대조 근거 |
|---|---|---|
| P1 동시 기부 | 확인 · 수정 | 실제 동시 2건 31,400,000원. `AuditV048RegressionTests:102–140`의 누적 600,000원·평판 +2·내역 각각 31,700,000/31,400,000원 통과. |
| P1 기업 설립 입력 초기화 | 미검증 · 서버 조치 확인 | `AuditV048RegressionTests:143` 일반일 refresh=false. 이름·서비스·출자액·창업팀 초안 코드 있음. 1x/2x와 강제 갱신 시 실제 필드·체크 복원은 브라우저 미접속. |
| P1 만료 매물 500 | 확인 · 수정 | 현금·대출 모두 302, 갱신 안내, 거래 없음. `AuditV048RegressionTests:163`. |
| P2 주식 예상 결제 차이 | 미검증 · 서버 수정 확인 | 구 화면 74,021,400,000원 대신 서버 예상 75,997,410,300원, 이전 실제값과 동일. 현행 체결·예수금 검산은 2.4절. JS가 화면에 최종 반영한 값은 못 봄. |
| P2 속보/매물판 D-day | 미검증 · 응답 수정 확인 | 1월 2일 tick·서버 HTML 모두 D-4. `app.js:3937` 부분 갱신 후 실제 DOM과 특수임대·재개발·퇴사 카운트다운은 미실측. |
| P2 예약 알림 분리 | 확인 · 수정 | `game-toasts.js:66–88,142` 및 `game-toasts.test.mjs`의 중요·직접 설정에서 종목·수량·잔량·사유와 다중 주문 구분 통과. |
| P2 매수 유동성 소진 즉시 취소 | 확인 · 수정 | `StockLimitOrderService.java:139–178`, `AuditV048RegressionTests:248`에서 유동성 0이면 대기, 예수금 부족은 취소. 부분 매수·매도 잔량 테스트 통과. |
| P2 패치 모달 버전 | 확인 · 문자열 불일치 수정 | 버전 파일, 렌더링 데이터, 모달의 0.5.0 일치 및 `AuditV048RegressionTests:394` 통과. 저장값에 따른 첫 노출·재접속 숨김은 별도 미검증. |
| 참고 P3 비서 급여·교육 | 확인 · 안내 수정 | `info.html:143–151`, `SecretaryOperationsService.java:347–416` 급여일·계약 종료 대상 구분. |
| 참고 성능 | 확인 · 5절 | 기존 수정 기록과 동일한 반복 측정의 7개 SQL 수 모두 유지. 시간은 환경 차이 존재. |

## 5. 성능

### 5.1 v0.4.8 점검 3절과 같은 실서버 경로

전용 H2 파일·릴리스 JAR에 단일 세션 순차 요청. 응답 본문 수신까지 클라이언트 경과 시간(ms)과 해당 구간의 Hibernate SQL 로그 행 수. 302는 후속 화면을 제외했다. 해금 전 도시·주식은 `auditperf`, 기업 설립은 `auditco` 182일. 기업 측정 중에는 Gradle도 실행 중이었다. 구버전 값은 과거 문서 값이지 동일 머신 재실행이 아니다.

| 구간 | v0.4.8 SQL | v0.4.8 ms | v0.5.0 SQL | v0.5.0 ms |
|---|---:|---:|---:|---:|
| 도시 재방문 2회 | 각각 125 | 305 / 235 | 각각 88 | 65.05 / 78.41 |
| 매물만 갱신 | 9 | 44 | 6 | 33.08 |
| 자산 흐름 / 업적 / 도움말 | 16 / 5 / 7 | 59 / 34 / 39 | 16 / 5 / 7 | 17.12 / 10.49 / 32.42 |
| 주식 첫 화면 | 2,742 | 1,888 | 134 | 124.82 |
| 주식 재방문 | 404 | 456 | 각각 129 | 124.10 / 95.22 |
| 기업 설립 화면 재방문 | 133 | 152 | 각각 80 | 263.00 / 228.31 |
| 바이트코어 매수 | 371 | 408 | 일반 17 / JSON 20 | 7.12 / 7.20 |

**첫 화면 범위 차이:** 구버전은 시장 초기화를 포함했다. 현행 HTTP에서는 4일째 주식 개방 이벤트에서 미리 초기화된다(`StockService.java:168–182`). 따라서 134와 2,742를 직접 비교해 개선율을 내면 안 된다. 매수도 구 기록은 엔드포인트를 구분하지 않았다. 현행은 각각 10주 일반 302, JSON 200 SUCCESS. 기업 실서버 시간은 과거보다 길지만 계정·동시 부하가 달라 성능 회귀로 단정하지 않았다.

### 5.2 초기화 포함 반복 측정

[기존 벤치마크](../../src/test/java/com/game/buildingstory/AuditPerformanceBenchmarkTests.java)의 MockMvc·인메모리 H2·Hibernate Statistics. 주식·기업 해금 및 현금/예수금 각 1조원은 테스트 픽스처로 만든 상태다. 조회는 3회 예열→15회, 매수 1회 예열→10회. 초기 진입은 1회. SQL은 해당 테스트가 기록한 **마지막 반복의 prepareStatementCount**, 시간은 최근접 순위 p50/p95(ms)다.

| 구간 | v0.4.8 수정 후 SQL | 이전 p50 / p95 | v0.5.0 SQL | 현행 p50 / p95 |
|---|---:|---:|---:|---:|
| 신규 도시 재방문 | 66 | 133.68 / 276.40 | 66 | 224.86 / 247.34 |
| 매물만 갱신 | 5 | 11.01 / 14.60 | 5 | 15.95 / 25.89 |
| 주식 최초(초기화 포함) | 2,517 | 1,139.32 단건 | 2,517 | 1,842.96 단건 |
| 주식 재방문 | 123 | 152.17 / 184.53 | 123 | 277.60 / 371.93 |
| 기업 설립 화면 재방문 | 51 | 52.56 / 83.45 | 51 | 115.95 / 141.92 |
| 일반 매수 | 16 | 12.77 / 21.73 | 16 | 18.49 / 28.99 |
| JSON 매수 | 20 | 10.00 / 14.53 | 20 | 17.01 / 30.84 |

SQL은 7구간 모두 이전 수정 후와 같고, 단건 초기화 및 반복 p50은 더 길었다. 환경·동시 작업·JIT가 달라 시간 차이의 원인은 미확정이다. 추가로 `CompanyPolishEnhancementsTests`의 운영 기업은 120 SQL, 10년 누적 모형은 124 SQL·HTML 328KB였다.

## 6. 미검증 범위

1. **Chrome 1264×749**: 네트워크 격리로 화면 접근이 차단됐다. 레이아웃·대비·콘솔, 스토리 연출·안내 재생·팝업, 1/2배속 및 모달별 정지, 날짜 전환 입력·스크롤·선택 유지, 단축키·테마·알림 조작, 첫 패치노트 재노출, 주식 미리보기의 실제 표시·차트·필터, CEO 폰 및 기업 확인창의 시각 동작은 미검증이다. 서버 HTML의 값과 JS 연결을 대조했어도 실제 렌더링 성공으로 세지 않았다.
2. Windows 배치 파일·설치판·실제 세이브 이관, QA 지원 없는 전 구간 해금은 검증하지 않았다. 저장 슬롯은 별도 로컬 프로필에서 생성한 신규 파일만 사용했다.
3. 구형 경매 타이머, 역제안 3회 소진 후 추가 요청, 재개발 모든 후속 분기, 비서 수동 해고·법인 장기 체불, 모든 기업 명령·모든 IPO 경로의 실제 UI를 전수 검증하지 않았다. 장기 시뮬레이션은 제시한 전략에 한정했다.
4. 타 계정 자원을 대상으로 한 직접 요청은 하지 않았다. 전 엔드포인트의 ID·수량 조합, 네트워크 재시도 패턴, 지속 고동시성 부하 및 동일 환경에서 구버전과의 쌍대 성능 비교는 미검증이다.

