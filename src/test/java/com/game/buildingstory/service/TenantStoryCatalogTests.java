package com.game.buildingstory.service;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class TenantStoryCatalogTests {

    private final BuildingCatalog buildingCatalog = new BuildingCatalog();
    private final StockCatalog stockCatalog = new StockCatalog();
    private final SecretaryCatalog secretaryCatalog = new SecretaryCatalog();

    @Test
    void everyBuildingSpecMapsToAGroup() {
        List<BuildingSpec> specs = buildingCatalog.all();
        assertThat(specs).hasSize(24);
        for (BuildingSpec spec : specs) {
            assertThat(TenantStoryCatalog.find(spec.typeName()))
                    .as("building typeName: %s", spec.typeName())
                    .isPresent();
        }
        assertThat(TenantStoryCatalog.find(null)).isEmpty();
        assertThat(TenantStoryCatalog.find("없는 건물")).isEmpty();
    }

    @Test
    void groupProfileCountsAndNameCountsMatchRequirements() {
        Map<String, Integer> expectedProfiles = new LinkedHashMap<>();
        expectedProfiles.put("원룸", 14);
        expectedProfiles.put("소형 아파트", 12);
        expectedProfiles.put("1층 상가", 14);
        expectedProfiles.put("의원 빌딩", 10);
        expectedProfiles.put("소형 오피스", 12);
        expectedProfiles.put("중형 업무빌딩", 12);
        expectedProfiles.put("소형 비즈니스호텔", 6);
        expectedProfiles.put("물류센터", 6);

        Set<String> personTypes = Set.of("원룸", "소형 아파트");

        for (var entry : expectedProfiles.entrySet()) {
            String typeName = entry.getKey();
            int expectedCount = entry.getValue();
            TenantStoryCatalog.Group group = TenantStoryCatalog.find(typeName).orElseThrow();

            assertThat(group.profiles()).as(typeName + " profiles").hasSize(expectedCount);
            assertThat(group.repair()).as(typeName + " repair").hasSize(4);
            assertThat(group.repairLate()).as(typeName + " repairLate").hasSize(4);
            assertThat(group.rentUp()).as(typeName + " rentUp").hasSize(4);
            assertThat(group.rentDown()).as(typeName + " rentDown").hasSize(4);

            if (personTypes.contains(typeName)) {
                assertThat(group.names()).as(typeName + " person names").hasSizeGreaterThanOrEqualTo(40);
                assertThat(group.profiles()).allSatisfy(p ->
                        assertThat(p.nameSuffix()).as(typeName + " " + p.role()).isEmpty());
            } else {
                assertThat(group.names()).as(typeName + " company names").hasSizeGreaterThanOrEqualTo(16);
                assertThat(group.profiles()).allSatisfy(p ->
                        assertThat(p.nameSuffix()).as(typeName + " " + p.role()).isNotBlank());
            }

            assertThat(new HashSet<>(group.names())).as(typeName + " unique names").hasSize(group.names().size());
        }
    }

    @Test
    void allTextsMeetLengthNonBlankAndNoDuplicateWithinGroup() {
        List<String> representativeTypes = List.of(
                "원룸", "소형 아파트", "1층 상가", "의원 빌딩",
                "소형 오피스", "중형 업무빌딩", "소형 비즈니스호텔", "물류센터"
        );

        for (String typeName : representativeTypes) {
            TenantStoryCatalog.Group group = TenantStoryCatalog.find(typeName).orElseThrow();
            Set<String> seenLines = new HashSet<>();

            for (TenantStoryCatalog.Profile p : group.profiles()) {
                assertThat(p.role()).as(typeName + " role").isNotBlank();
                for (String speech : List.of(p.arrive(), p.settled(), p.longStay())) {
                    assertThat(speech).as(typeName + " " + p.role()).isNotBlank();
                    assertThat(speech.length()).as(typeName + " " + p.role() + ": " + speech).isLessThanOrEqualTo(40);
                    assertThat(seenLines.add(speech)).as("duplicate in " + typeName + ": " + speech).isTrue();
                }
                assertThat(p.leave()).as(typeName + " leave").isNotBlank();
                assertThat(p.leave().length()).as(typeName + " leave: " + p.leave()).isLessThanOrEqualTo(18);
                assertThat(seenLines.add(p.leave())).as("duplicate leave in " + typeName + ": " + p.leave()).isTrue();
            }

            for (List<String> reactionList : List.of(group.repair(), group.repairLate(), group.rentUp(), group.rentDown())) {
                for (String line : reactionList) {
                    assertThat(line).as(typeName + " reaction").isNotBlank();
                    assertThat(line.length()).as(typeName + " reaction: " + line).isLessThanOrEqualTo(40);
                    assertThat(seenLines.add(line)).as("duplicate reaction in " + typeName + ": " + line).isTrue();
                }
            }
            for (String line : group.repairLate()) {
                assertThat(line).as(typeName + " repairLate should not claim a full month passed: " + line)
                        .doesNotContain("한 달");
            }
        }
    }

    @Test
    void namesDoNotCollideWithSecretariesStocksOrClients() {
        Set<String> forbidden = new HashSet<>();
        secretaryCatalog.all().forEach(s -> forbidden.add(s.name()));
        stockCatalog.all().forEach(s -> forbidden.add(s.name()));
        CompanyClientCatalog.clients().forEach(c -> forbidden.add(c.clientName()));
        forbidden.addAll(List.of("프론티어AI", "모두AI", "트러스트랩"));

        List<String> representativeTypes = List.of(
                "원룸", "소형 아파트", "1층 상가", "의원 빌딩",
                "소형 오피스", "중형 업무빌딩", "소형 비즈니스호텔", "물류센터"
        );
        for (String typeName : representativeTypes) {
            TenantStoryCatalog.Group group = TenantStoryCatalog.find(typeName).orElseThrow();
            for (String baseName : group.names()) {
                assertThat(forbidden).doesNotContain(baseName);
                for (TenantStoryCatalog.Profile profile : group.profiles()) {
                    String fullName = (baseName + profile.nameSuffix()).trim();
                    assertThat(forbidden).doesNotContain(fullName);
                }
            }
        }
    }
}
