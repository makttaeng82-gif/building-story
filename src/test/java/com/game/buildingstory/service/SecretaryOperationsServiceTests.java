package com.game.buildingstory.service;

import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.OwnedPropertyManagerRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class SecretaryOperationsServiceTests {

    @Test
    void unsupportedSecretaryEffectKeepsCatalogSummary() {
        SecretarySpec unsupported = new SecretarySpec(
                "secretary-future", "미래 비서", "연구원", "/future.png", 1_000_000L, 1,
                "기본 효과", "성장 효과", "성장 설명", "미지원 특수효과", "기존 요약", "특수효과 설명"
        );
        SecretaryCatalog catalog = new SecretaryCatalog() {
            @Override
            public Optional<SecretarySpec> find(String key) {
                return "secretary-future".equals(key) ? Optional.of(unsupported) : Optional.empty();
            }
        };
        SecretaryOperationsService service = new SecretaryOperationsService(
                mock(PlayerRepository.class),
                mock(OwnedBuildingRepository.class),
                mock(OwnedSecretaryRepository.class),
                mock(OwnedPropertyManagerRepository.class),
                mock(PlayerCompanyRepository.class),
                mock(MonthlyRecordRepository.class),
                mock(BuildingCatalog.class),
                mock(ReputationCatalog.class),
                catalog,
                mock(CompanyCashLedgerService.class),
                mock(SecretaryProfileService.class)
        );
        OwnedSecretary secretary = new OwnedSecretary(new Player("future-secretary-test", "hash"), "secretary-future", 1);

        assertThat(service.appliedSpecialEffectSummary(secretary)).isEqualTo("미지원 특수효과 기존 요약");
    }
}
