package com.game.buildingstory.service;

import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 수리 방치 퇴거 버그로 남은 보증금을 시작할 때 정리한다.
 * 공실에 남은 보증금과, 퇴거 예고 없이 월세형으로 살고 있는 건물의 보증금은
 * 정상 상태에서 나올 수 없다. 플레이어 현금은 건드리지 않고 장부 금액만 0으로 맞춘다.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class StaleDepositMigration implements ApplicationRunner {
    private final OwnedBuildingRepository ownedBuildingRepository;

    public StaleDepositMigration(OwnedBuildingRepository ownedBuildingRepository) {
        this.ownedBuildingRepository = ownedBuildingRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        clearStaleDeposits();
    }

    @Transactional
    public int clearStaleDeposits() {
        int cleared = 0;
        for (OwnedBuilding building : ownedBuildingRepository.findAll()) {
            if (building.getHeldDepositAmount() <= 0L) {
                continue;
            }
            boolean vacant = !building.isOccupied();
            boolean monthlyWithoutNotice = building.isOccupied()
                    && !building.isDepositMode()
                    && !building.hasMoveOutNotice();
            if (!vacant && !monthlyWithoutNotice) {
                continue;
            }
            building.releaseDeposit();
            ownedBuildingRepository.save(building);
            cleared++;
        }
        return cleared;
    }
}
