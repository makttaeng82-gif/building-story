package com.game.buildingstory;

import com.game.buildingstory.domain.CompanyDepartment;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.CompanyServiceIncident;
import com.game.buildingstory.domain.CompanyServiceIncidentSeverity;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.CompanyServiceIncidentRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.CompanyServiceIncidentService;
import com.game.buildingstory.service.CompanySettlementService;
import com.game.buildingstory.web.CompanyCrisisEventView;
import com.game.buildingstory.web.MoneyText;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 사옥 무대(치명 장애 발생·해결, 운영중단·재가동) 및 상단 사옥 상태 사진 검증.
 */
@SpringBootTest
@Transactional
class CompanyCrisisStageTests {

    @Autowired PlayerRepository playerRepository;
    @Autowired PlayerCompanyRepository companyRepository;
    @Autowired CompanyDepartmentRepository departmentRepository;
    @Autowired CompanyServiceIncidentRepository incidentRepository;
    @Autowired CompanyServiceIncidentService incidentService;
    @Autowired CompanySettlementService settlementService;
    @Autowired MoneyText moneyText;

    private PlayerCompany createCompany(String username, long cash) {
        Player player = playerRepository.save(new Player(username, "pw"));
        player.addCash(500_000_000_000L);
        PlayerCompany company = companyRepository.save(new PlayerCompany(
                player, "테스트AI", "테스트서비스", 100_000_000_000L, cash, 1_000_000L, 1));
        ReflectionTestUtils.setField(company, "tutorialStage",
                com.game.buildingstory.domain.CompanyTutorialStage.COMPLETED);
        for (CompanyDepartmentType type : new CompanyDepartmentType[]{
                CompanyDepartmentType.AI_DEVELOPMENT,
                CompanyDepartmentType.SALES_MARKETING,
                CompanyDepartmentType.SERVICE_OPERATIONS
        }) {
            departmentRepository.save(new CompanyDepartment(company, type));
        }
        return company;
    }

    @Test
    void legacySaveAlreadySuspendedOrInCriticalIncidentDoesNotEmitStaleScenes() {
        PlayerCompany company = createCompany("crisis_legacy", 0L);
        company.suspendOperations(50_000_000_000L);
        // 옛 세이브는 latestOperationEvent / latestIncidentEvent가 null
        assertThat(company.getLatestOperationEvent()).isNull();
        assertThat(company.getLatestIncidentEvent()).isNull();

        var scenes = CompanyCrisisEventView.scenesFor(
                company.getPlayer(), company, 3, Optional.empty(), Map.of(), "", "", moneyText);
        assertThat(scenes).isEmpty();

        var photo = CompanyCrisisEventView.photoState(company, 3, "본사", 2, 4, Optional.empty());
        assertThat(photo.state()).isEqualTo("SUSPENDED");
        assertThat(photo.alt()).contains("운영 중단");
    }

    @Test
    void criticalIncidentTitleAndNextLineMatchTypeAndStatus() {
        PlayerCompany company = createCompany("crisis_inc", 200_000_000_000L);
        CompanyServiceIncident computeInc = incidentRepository.save(new CompanyServiceIncident(
                company, CompanyServiceIncidentSeverity.CRITICAL, false, true, 5, 1000,
                1_000_000_000L, 180, 120, 2_000_000_000L));
        company.recordIncidentEvent("incident:" + computeInc.getId() + ":COMPUTE:5");

        // 1) RESPONSE_REQUIRED -> [장애 대응하기] 안내 표시
        var reqScenes = CompanyCrisisEventView.scenesFor(
                company.getPlayer(), company, 2, Optional.of(computeInc), Map.of(), "", "", moneyText);
        assertThat(reqScenes).hasSize(1);
        assertThat(reqScenes.getFirst().mode()).isEqualTo("incident");
        assertThat(reqScenes.getFirst().title()).isEqualTo("연산장비 장애가 났습니다");
        assertThat(reqScenes.getFirst().next()).contains("[장애 대응하기]");

        // 2) RESPONSE_IN_PROGRESS -> 이미 대응 중 문구로 변경 ([장애 대응하기] 미표시)
        computeInc.startCriticalResponse(60, 40);
        departmentRepository.findByCompanyAndDepartmentType(company, CompanyDepartmentType.AI_DEVELOPMENT)
                .orElseThrow().reserveMajorWork(60, 2, 200);
        departmentRepository.findByCompanyAndDepartmentType(company, CompanyDepartmentType.SERVICE_OPERATIONS)
                .orElseThrow().reserveMajorWork(40, 2, 200);
        company.reserveMajorWork(4);
        company.reserveMajorWork(4);
        var progScenes = CompanyCrisisEventView.scenesFor(
                company.getPlayer(), company, 2, Optional.of(computeInc), Map.of(), "", "", moneyText);
        assertThat(progScenes).hasSize(1);
        assertThat(progScenes.getFirst().next()).doesNotContain("[장애 대응하기]").contains("긴급 대응");

        // 3) FAILED(운영중단으로 실패) -> fixed 이벤트가 기록되지 않아 "해결" 장면이 나오지 않음
        incidentService.failActiveResponse(company);
        assertThat(company.getLatestIncidentEvent()).doesNotStartWith("fixed:");
        var failedScenes = CompanyCrisisEventView.scenesFor(
                company.getPlayer(), company, 2, Optional.empty(), Map.of(), "", "", moneyText);
        assertThat(failedScenes).isEmpty();
    }

    @Test
    void anotherIncidentClearsUnseenResolution() {
        PlayerCompany company = createCompany("new_incident", 200_000_000_000L);
        for (var severity : java.util.List.of(CompanyServiceIncidentSeverity.MINOR, CompanyServiceIncidentSeverity.MAJOR)) {
            company.recordIncidentEvent("fixed:42:SERVICE:" + company.getMarketMonthsProcessed());
            company.applyServiceIncident(severity, false);
            assertThat(company.getLatestIncidentEvent()).isNull();
            assertThat(CompanyCrisisEventView.scenesFor(company.getPlayer(), company, 4,
                    Optional.empty(), Map.of(), "", "", moneyText)).isEmpty();
        }
    }

    @Test
    void completedCriticalIncidentEmitsFixedScene() {
        PlayerCompany company = createCompany("crisis_fixed", 200_000_000_000L);
        CompanyServiceIncident inc = incidentRepository.save(new CompanyServiceIncident(
                company, CompanyServiceIncidentSeverity.CRITICAL, false, false, 6, 1000,
                1_000_000_000L, 60, 40, 2_000_000_000L));
        inc.startCriticalResponse(60, 40);
        departmentRepository.findByCompanyAndDepartmentType(company, CompanyDepartmentType.AI_DEVELOPMENT)
                .orElseThrow().reserveMajorWork(60, 2, 200);
        departmentRepository.findByCompanyAndDepartmentType(company, CompanyDepartmentType.SERVICE_OPERATIONS)
                .orElseThrow().reserveMajorWork(40, 2, 200);
        company.reserveMajorWork(4);
        company.reserveMajorWork(4);

        incidentService.processSuccessfulMonth(company, 50.0);

        assertThat(company.getLatestIncidentEvent()).startsWith("fixed:" + inc.getId() + ":SERVICE:");
        var scenes = CompanyCrisisEventView.scenesFor(
                company.getPlayer(), company, 4, Optional.empty(), Map.of(), "", "", moneyText);
        assertThat(scenes).hasSize(1);
        assertThat(scenes.getFirst().mode()).isEqualTo("fixed");
        assertThat(scenes.getFirst().title()).isEqualTo("서비스가 돌아왔습니다");
    }

    @Test
    void stopAndResumeScenesUseActualUnpaidAndOpsSecretaryFallback() {
        PlayerCompany company = createCompany("crisis_op", 0L);
        Player player = company.getPlayer();
        company.suspendOperations(124_000_000_000L);
        company.recordOperationEvent("stop:12:124000000000");

        var stopScenes = CompanyCrisisEventView.scenesFor(
                player, company, 5, Optional.empty(), Map.of(), "", "", moneyText);
        assertThat(stopScenes).hasSize(1);
        assertThat(stopScenes.getFirst().mode()).isEqualTo("stop");
        assertThat(stopScenes.getFirst().sub()).contains("1240억원");

        // 유상증자로 재가동
        String msg = settlementService.contributeAndResume(player.getId(), 300_000_000_000L);
        assertThat(msg).contains("기업 운영 재개");
        assertThat(company.getLatestOperationEvent()).startsWith("resume:");

        // 비서 없음 -> who/say/face 비어 있음
        var resumeNoSec = CompanyCrisisEventView.scenesFor(
                player, company, 5, Optional.empty(), Map.of(), "", "", moneyText);
        assertThat(resumeNoSec).hasSize(1);
        assertThat(resumeNoSec.getFirst().mode()).isEqualTo("resume");
        assertThat(resumeNoSec.getFirst().say()).isEmpty();
        assertThat(resumeNoSec.getFirst().face()).isEmpty();

        // 운영 담당 비서(secretary-1) 있음 -> 실제 이름·얼굴·대사 포함
        OwnedSecretary opsSec = new OwnedSecretary(player, "secretary-1", 10);
        var resumeWithSec = CompanyCrisisEventView.scenesFor(
                player, company, 5, Optional.empty(), Map.of("secretary-1", opsSec), "설아름", "/assets/secretaries/secretary-1.png", moneyText);
        assertThat(resumeWithSec).hasSize(1);
        assertThat(resumeWithSec.getFirst().who()).contains("설아름");
        assertThat(resumeWithSec.getFirst().face()).isNotBlank();
        assertThat(resumeWithSec.getFirst().say()).contains("대표님");
    }

    @Test
    void hqPhotoStateReflectsNormalCriticalAndSuspended() {
        PlayerCompany company = createCompany("crisis_photo", 100_000_000_000L);
        var normal = CompanyCrisisEventView.photoState(company, 5, "글로벌 본사", 2, 4, Optional.empty());
        assertThat(normal.state()).isEqualTo("NORMAL");
        assertThat(normal.imagePath()).isEqualTo("/assets/hq/night5.webp");
        assertThat(normal.alt()).contains("2 / 4");

        CompanyServiceIncident crit = new CompanyServiceIncident(
                company, CompanyServiceIncidentSeverity.CRITICAL, false, false, 1, 100, 1L, 180, 120, 1L);
        var critical = CompanyCrisisEventView.photoState(company, 5, "글로벌 본사", 2, 4, Optional.of(crit));
        assertThat(critical.state()).isEqualTo("CRITICAL");
        assertThat(critical.alt()).contains("비상등");

        company.suspendOperations(10_000_000_000L);
        var suspended = CompanyCrisisEventView.photoState(company, 5, "글로벌 본사", 0, 4, Optional.of(crit));
        assertThat(suspended.state()).isEqualTo("SUSPENDED");
        assertThat(suspended.alt()).contains("소등");
    }

    @Test
    void staleFixedAndResumeEventsOlderThanTwoMonthsAreSkipped() {
        PlayerCompany company = createCompany("crisis_stale", 200_000_000_000L);
        Player player = company.getPlayer();
        ReflectionTestUtils.setField(company, "marketMonthsProcessed", 15);
        // 2개월 경과 해결(period 13, 현재 15) + 60일 경과 재가동(day 2, 현재 62) -> 재생 안 함
        company.recordIncidentEvent("fixed:77:SERVICE:13");
        for (int i = 0; i < 61; i++) player.advanceDay();
        company.recordOperationEvent("resume:2:50000000000");

        var stale = CompanyCrisisEventView.scenesFor(
                player, company, 3, Optional.empty(), Map.of(), "", "", moneyText);
        assertThat(stale).isEmpty();

        // 2개월 미만 해결(period 14) + 60일 미만 재가동(day 3) -> 재생함
        company.recordIncidentEvent("fixed:78:SERVICE:14");
        company.recordOperationEvent("resume:3:50000000000");
        var fresh = CompanyCrisisEventView.scenesFor(
                player, company, 3, Optional.empty(), Map.of(), "", "", moneyText);
        assertThat(fresh).hasSize(2);
    }
}
