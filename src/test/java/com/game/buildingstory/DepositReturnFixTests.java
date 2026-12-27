package com.game.buildingstory;

import com.game.buildingstory.domain.Loan;
import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.RecordType;
import com.game.buildingstory.repo.LoanRepository;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.SettlementService;
import com.game.buildingstory.service.StaleDepositMigration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:deposit-return-fix;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class DepositReturnFixTests {
    @Autowired private PlayerRepository playerRepository;
    @Autowired private OwnedBuildingRepository buildingRepository;
    @Autowired private MonthlyRecordRepository recordRepository;
    @Autowired private LoanRepository loanRepository;
    @Autowired private SettlementService settlementService;
    @Autowired private StaleDepositMigration staleDepositMigration;

    @Test
    void neglectedDepositGetsAFifteenDayNoticeThenRefundsTheDeposit() {
        Player player = newPlayer("neglect-refund", 50_000_000L);
        OwnedBuilding building = neglectedBuilding(player, 15_000_000L, true, true);

        String notice = settlementService.runDailySettlement(player);

        assertThat(building.isOccupied()).isTrue();
        assertThat(building.hasMoveOutNotice()).isTrue();
        assertThat(building.getMoveOutNoticeDaysLeft()).isEqualTo(15);
        assertThat(building.getHeldDepositAmount()).isEqualTo(15_000_000L);
        assertThat(notice).contains("수리 방치", "1,500만원");
        assertThat(moveOutRecords(player))
                .singleElement()
                .satisfies(record -> {
                    assertThat(record.getTitle()).contains("수리 방치").contains("예고");
                    assertThat(record.getMemo()).contains("수리 방치", "1,500만원");
                });

        for (int day = 0; day < 14; day++) {
            player.advanceDay();
            settlementService.runDailySettlement(player);
        }
        assertThat(building.hasMoveOutNotice()).isTrue();
        assertThat(building.getMoveOutNoticeDaysLeft()).isEqualTo(1);

        long cashBeforeRefund = player.getCash();
        player.advanceDay();
        String refundNotice = settlementService.runDailySettlement(player);

        assertThat(building.isOccupied()).isFalse();
        assertThat(building.hasMoveOutNotice()).isFalse();
        assertThat(building.getHeldDepositAmount()).isZero();
        assertThat(player.getCash()).isEqualTo(cashBeforeRefund - 15_000_000L);
        assertThat(refundNotice).contains("수리 방치", "보증금 -1,500만원");
        assertThat(depositRefundRecords(player))
                .singleElement()
                .satisfies(record -> {
                    assertThat(record.getAmount()).isEqualTo(-15_000_000L);
                    assertThat(record.getMemo()).contains("수리 방치", "현금 반환 완료");
                });
    }

    @Test
    void neglectedDepositShortfallBecomesAnEmergencyLoan() {
        Player player = newPlayer("neglect-loan", 50_000_000L);
        OwnedBuilding building = neglectedBuilding(player, 15_000_000L, true, true);
        settlementService.runDailySettlement(player);
        for (int day = 0; day < 14; day++) {
            player.advanceDay();
            settlementService.runDailySettlement(player);
        }
        setCash(player, 2_000_000L);

        player.advanceDay();
        String notice = settlementService.runDailySettlement(player);

        assertThat(building.isOccupied()).isFalse();
        assertThat(building.getHeldDepositAmount()).isZero();
        assertThat(player.getCash()).isZero();
        assertThat(loanRepository.findByPlayer(player))
                .singleElement()
                .extracting(Loan::getPrincipal)
                .isEqualTo(13_000_000L);
        assertThat(notice).contains("수리 방치", "부족분 1,300만원 대출");
        assertThat(depositRefundRecords(player))
                .singleElement()
                .satisfies(record -> {
                    assertThat(record.getAmount()).isEqualTo(-2_000_000L);
                    assertThat(record.getMemo()).contains("수리 방치", "부족분 1,300만원 대출 전환");
                });
    }

    @Test
    void existingMoveOutNoticeIsNotResetWhenTheNextMonthStarts() {
        Player player = newPlayer("neglect-existing-notice", 50_000_000L);
        OwnedBuilding building = neglectedBuilding(player, 15_000_000L, true, true);
        building.startMoveOutNotice(10);
        while (player.getDay() != 1 || player.getMonth() < 2) {
            player.advanceDay();
        }

        settlementService.runDailySettlement(player);

        assertThat(building.isOccupied()).isTrue();
        assertThat(building.hasMoveOutNotice()).isTrue();
        assertThat(building.getMoveOutNoticeDaysLeft()).isEqualTo(9);
        assertThat(building.getHeldDepositAmount()).isEqualTo(15_000_000L);
        assertThat(moveOutRecords(player)).isEmpty();
    }

    @Test
    void monthlyRentTenantWithoutDepositStillLeavesImmediately() {
        Player player = newPlayer("neglect-monthly", 50_000_000L);
        OwnedBuilding building = neglectedBuilding(player, 0L, false, true);

        String notice = settlementService.runDailySettlement(player);

        assertThat(building.isOccupied()).isFalse();
        assertThat(building.hasMoveOutNotice()).isFalse();
        assertThat(building.getHeldDepositAmount()).isZero();
        assertThat(notice).contains("수리 방치로 퇴거");
        assertThat(moveOutRecords(player))
                .singleElement()
                .satisfies(record -> assertThat(record.getTitle()).isEqualTo("수리 방치 퇴거"));
    }

    @Test
    void staleSaveDepositsAreClearedWithoutTakingCashAndNormalDepositsStay() {
        Player player = newPlayer("stale-cleanup", 5_000_000L);
        OwnedBuilding vacantStale = building(player, 1, "빈 건물 옛 보증금", false, false, 15_000_000L, 0);
        OwnedBuilding monthlyStale = building(player, 2, "월세 건물 옛 보증금", false, true, 7_000_000L, 0);
        OwnedBuilding normalDeposit = building(player, 3, "정상 반전세", true, true, 20_000_000L, 0);
        OwnedBuilding normalNotice = building(player, 4, "정상 반전세 예고", true, true, 10_000_000L, 15);
        OwnedBuilding monthlyWithNotice = building(player, 5, "월세 퇴거 예고", false, true, 3_000_000L, 15);

        int cleared = staleDepositMigration.clearStaleDeposits();

        assertThat(cleared).isEqualTo(2);
        assertThat(vacantStale.getHeldDepositAmount()).isZero();
        assertThat(monthlyStale.getHeldDepositAmount()).isZero();
        assertThat(normalDeposit.getHeldDepositAmount()).isEqualTo(20_000_000L);
        assertThat(normalNotice.getHeldDepositAmount()).isEqualTo(10_000_000L);
        assertThat(monthlyWithNotice.getHeldDepositAmount()).isEqualTo(3_000_000L);
        assertThat(player.getCash()).isEqualTo(5_000_000L);
    }

    @Test
    void normalDepositTenantWithoutNoticeIsLeftAlone() {
        Player player = newPlayer("normal-deposit", 5_000_000L);
        OwnedBuilding building = building(player, 1, "정상 반전세", true, true, 15_000_000L, 0);

        int cleared = staleDepositMigration.clearStaleDeposits();

        assertThat(cleared).isZero();
        assertThat(building.isOccupied()).isTrue();
        assertThat(building.isDepositMode()).isTrue();
        assertThat(building.getHeldDepositAmount()).isEqualTo(15_000_000L);
        assertThat(player.getCash()).isEqualTo(5_000_000L);
    }

    private Player newPlayer(String name, long cash) {
        Player player = new Player(name + "-" + System.nanoTime(), "hash");
        player.updateTestChances(0, 0, 0);
        if (cash > player.getCash()) {
            player.addCash(cash - player.getCash());
        } else if (cash < player.getCash()) {
            player.spendCash(player.getCash() - cash);
        }
        return playerRepository.save(player);
    }

    private OwnedBuilding neglectedBuilding(Player player, long deposit, boolean depositMode, boolean occupied) {
        OwnedBuilding building = building(player, 1, "수리 방치 건물", depositMode, occupied, deposit, 0);
        building.requestRepair();
        building.advanceRepairNeglectMonth();
        return buildingRepository.save(building);
    }

    private OwnedBuilding building(Player player, int slot, String name, boolean depositMode, boolean occupied,
                                   long deposit, int noticeDays) {
        OwnedBuilding building = new OwnedBuilding(
                player, "청주", slot, "원룸", name, 30_000_000L, 30_000_000L, 375_000L, 0);
        building.setDepositMode(depositMode);
        if (occupied) {
            building.moveIn(player.getElapsedDays() - 60);
        }
        if (deposit > 0L) {
            building.holdDeposit(deposit);
        }
        if (noticeDays > 0) {
            building.startMoveOutNotice(noticeDays);
        }
        return buildingRepository.save(building);
    }

    private void setCash(Player player, long amount) {
        if (amount > player.getCash()) {
            player.addCash(amount - player.getCash());
        } else if (amount < player.getCash()) {
            player.spendCash(player.getCash() - amount);
        }
    }

    private List<MonthlyRecord> moveOutRecords(Player player) {
        return recordRepository.findByPlayerAndElapsedDaysGreaterThanEqualOrderByElapsedDaysDescIdDesc(player, 0)
                .stream()
                .filter(record -> record.getType() == RecordType.MOVE_OUT)
                .toList();
    }

    private List<MonthlyRecord> depositRefundRecords(Player player) {
        return recordRepository.findByPlayerAndElapsedDaysGreaterThanEqualOrderByElapsedDaysDescIdDesc(player, 0)
                .stream()
                .filter(record -> record.getType() == RecordType.TENANT_DEPOSIT)
                .filter(record -> record.getTitle().contains("보증금 반환"))
                .toList();
    }
}
