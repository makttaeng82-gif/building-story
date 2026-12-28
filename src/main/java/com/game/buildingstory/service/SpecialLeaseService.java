package com.game.buildingstory.service;

import com.game.buildingstory.domain.EconomyBalanceRules;
import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.RecordType;
import com.game.buildingstory.domain.SpecialLease;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.OwnedPropertyManagerRepository;
import com.game.buildingstory.repo.PlayerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.ToLongFunction;

@Service
public class SpecialLeaseService {
    private static final int OFFER_DAYS = 15;
    private static final int MONTHLY_OFFER_CHANCE = 30;
    private static final int HIGH_VACANCY_OFFER_CHANCE = 50;
    private static final int HIGH_VACANCY_THRESHOLD = 5;
    private static final int RENEWAL_OFFER_CHANCE = 65;

    private final OwnedBuildingRepository buildings;
    private final PlayerRepository players;
    private final MonthlyRecordRepository records;
    private final ReputationCatalog reputation;
    private final SecretaryRecruitService secretaries;
    private final SecretaryOperationsService secretaryOperations;
    private final SecretaryProfileService secretaryProfiles;
    private final OwnedPropertyManagerRepository propertyManagers;

    public SpecialLeaseService(
            OwnedBuildingRepository buildings,
            PlayerRepository players,
            MonthlyRecordRepository records,
            ReputationCatalog reputation,
            SecretaryRecruitService secretaries,
            SecretaryOperationsService secretaryOperations,
            SecretaryProfileService secretaryProfiles,
            OwnedPropertyManagerRepository propertyManagers
    ) {
        this.buildings = buildings;
        this.players = players;
        this.records = records;
        this.reputation = reputation;
        this.secretaries = secretaries;
        this.secretaryOperations = secretaryOperations;
        this.secretaryProfiles = secretaryProfiles;
        this.propertyManagers = propertyManagers;
    }

    public void scheduleMonthlyOffer(Player player) {
        var rng = ThreadLocalRandom.current();
        long vacantEligible = buildings.findByPlayerOrderById(player).stream()
                .filter(b -> eligible(player, b))
                .count();
        int offerChance = vacantEligible >= HIGH_VACANCY_THRESHOLD ? HIGH_VACANCY_OFFER_CHANCE : MONTHLY_OFFER_CHANCE;
        // The tick runs this on day 1; persist the result rather than rolling again when the page opens.
        player.scheduleSpecialLeaseOffer(rng.nextInt(100) < offerChance
                ? player.getElapsedDays() + rng.nextInt(5, 21) - 1 : null);
    }

    public String closeEndedLeases(Player player, List<OwnedBuilding> portfolio) {
        var rng = ThreadLocalRandom.current();
        int ended = 0;
        int renewed = 0;
        int today = player.getElapsedDays();
        for (OwnedBuilding building : portfolio) {
            if (building.hasActiveSpecialLease() && building.getSpecialLease().getRemainingPayments() == 0) {
                SpecialLease endedLease = building.getSpecialLease();
                int agingDays = endedLease.getAcceleratedAgingDays();
                String prevType = endedLease.getTenantType();
                long prevNormalRent = endedLease.getNormalRent();
                int prevRate = endedLease.getRentRatePercent();
                int prevTerm = endedLease.getTermMonths();
                int prevUpfront = endedLease.getUpfrontMonths();

                if (agingDays > 0) {
                    building.accelerateAgingDays(today, agingDays);
                }
                building.moveOut();

                boolean canRenew = eligible(player, building)
                        && !endedLease.isRenewalOffer()
                        && rng.nextInt(100) < RENEWAL_OFFER_CHANCE;
                if (canRenew) {
                    int renewalRate = Math.min(115, prevRate + 3);
                    building.offerSpecialLease(
                            today + OFFER_DAYS,
                            prevNormalRent,
                            prevTerm,
                            prevType,
                            renewalRate,
                            prevUpfront,
                            true
                    );
                    record(player, building, RecordType.MOVE_OUT, "특수임대 재계약 제안",
                            building.getSpecialLease().getTenantName() + " · 월세 " + renewalRate + "% 연장 제안");
                    renewed++;
                } else {
                    String memo = agingDays > 0 ? "공실 전환 · 시설 마모로 노후 +" + agingDays + "일" : "공실 전환";
                    record(player, building, RecordType.MOVE_OUT, "특수임대 계약 종료", memo);
                    ended++;
                }
            }
        }
        StringBuilder sb = new StringBuilder();
        if (ended > 0) sb.append("특수임대 ").append(ended).append("건 계약 종료");
        if (renewed > 0) {
            if (!sb.isEmpty()) sb.append(" · ");
            sb.append("특수임대 재계약 제안 ").append(renewed).append("건 도착");
        }
        return sb.toString();
    }

    public String offerOnScheduledDay(Player player, ToLongFunction<OwnedBuilding> ordinaryRent) {
        if (!player.takeSpecialLeaseOfferToday() || !cityUnlocked(player, "세종")) return "";
        int day = player.getElapsedDays();
        var portfolio = buildings.findByPlayerOrderById(player);
        var eligibleAll = portfolio.stream().filter(b -> eligible(player, b)).toList();
        if (eligibleAll.isEmpty()) return "";
        long activeOffers = portfolio.stream().filter(b -> b.hasSpecialLeaseOffer(day)).count();
        int maxConcurrentOffers = eligibleAll.size() >= HIGH_VACANCY_THRESHOLD ? 2 : 1;
        if (activeOffers >= maxConcurrentOffers) return "";
        var candidates = eligibleAll.stream().filter(b -> !b.hasSpecialLeaseOffer(day)).toList();
        if (candidates.isEmpty()) return "";
        var rng = ThreadLocalRandom.current();
        OwnedBuilding target = candidates.get(rng.nextInt(candidates.size()));

        int roll = rng.nextInt(100);
        String tenantType;
        int termMonths;
        int rentRate;
        int upfrontMonths = 0;
        if (roll < 40) {
            tenantType = SpecialLease.TYPE_ENTERPRISE;
            termMonths = rng.nextInt(12, 19);
            rentRate = rng.nextInt(88, 93);
        } else if (roll < 72) {
            tenantType = SpecialLease.TYPE_CONSULTING;
            termMonths = rng.nextInt(6, 13);
            rentRate = rng.nextInt(96, 103);
        } else {
            tenantType = SpecialLease.TYPE_STARTUP;
            termMonths = rng.nextInt(6, 10);
            rentRate = rng.nextInt(104, 113);
        }

        target.offerSpecialLease(day + OFFER_DAYS, ordinaryRent.applyAsLong(target), termMonths,
                tenantType, rentRate, upfrontMonths, false);
        return "특수임대 제안 · " + target.getCity() + " " + target.getName()
                + " (" + target.getSpecialLease().getTenantCategoryLabel() + ")";
    }

    @Transactional(readOnly = true)
    public Optional<Offer> offer(Player player, long buildingId) {
        return ownedBuilding(player, buildingId)
                .filter(b -> b.hasSpecialLeaseOffer(player.getElapsedDays()))
                .filter(b -> eligible(player, b))
                .map(b -> {
                    SpecialLease lease = b.getSpecialLease();
                    SecretaryHint hint = buildSecretaryHint(player, b, lease);
                    String greeting = pickIntroDialogue(lease, b);
                    return new Offer(
                            buildingId,
                            b.getName(),
                            b.getCity(),
                            lease.getTenantName(),
                            lease,
                            player.ddayText(lease.getExpiresDay() - player.getElapsedDays()),
                            player.dateTextAfterDays(player.getDaysInCurrentMonth() - player.getDay() + 1),
                            greeting,
                            hint,
                            player.getUsername()
                    );
                });
    }

    @Transactional(readOnly = true)
    public Optional<String> previewNegotiation(Player player, long buildingId, int expiresDay,
                                               int proposedRate, int proposedTerm) {
        return ownedBuilding(player, buildingId)
                .filter(b -> b.hasSpecialLeaseOffer(player.getElapsedDays())
                        && b.getSpecialLease().getExpiresDay() == expiresDay
                        && b.getSpecialLease().getRemainingNegotiationRounds() > 0)
                .map(b -> assessProposal(player, b, proposedRate, proposedTerm).risk().name());
    }

    @Transactional
    public NegotiationReply negotiate(long playerId, long buildingId, int expiresDay,
                                      int proposedRentRate, int proposedTermMonths) {
        Player player = players.findByIdForUpdate(playerId).orElseThrow();
        OwnedBuilding building = ownedBuilding(player, buildingId).orElse(null);
        if (building == null || !building.hasSpecialLeaseOffer(player.getElapsedDays())
                || building.getSpecialLease().getExpiresDay() != expiresDay) {
            return NegotiationReply.error("진행 중인 임대 제안이 없습니다.");
        }
        SpecialLease lease = building.getSpecialLease();
        if (lease.getRemainingNegotiationRounds() <= 0) {
            return NegotiationReply.error("이미 최대 협상 횟수(3회)를 모두 사용했습니다.");
        }

        int clampedRate = Math.max(60, Math.min(130, proposedRentRate));
        int clampedTerm = Math.max(3, Math.min(24, proposedTermMonths));
        if (clampedRate == lease.getRentRatePercent() && clampedTerm == lease.getTermMonths()) {
            return NegotiationReply.error("현재 조건과 동일합니다. 월세나 기간을 변경해 역제안해 주세요.");
        }

        ProposalAssessment proposal = assessProposal(player, building, clampedRate, clampedTerm);
        int currentRate = lease.getRentRatePercent();
        int currentTerm = lease.getTermMonths();
        int prevLastAsk = lease.getLastProposedRentRate();
        int buildingRentAdj = building.getRentAdjustmentPercent();
        boolean redLineActive = lease.isRedLineDeclared();
        boolean stubbornHold = proposal.stubbornHold();
        boolean meetInMiddle = proposal.meetInMiddle();
        boolean conceded = proposal.conceded();
        int effectiveMaxRate = proposal.effectiveMaxRate();
        int acceptanceChance = proposal.acceptanceChance();
        var rng = ThreadLocalRandom.current();

        // 0-A. 상대가 절충안을 냈는데 오히려 이전 요구보다 더 높게 부름 (예: 95→93 역제안 받았는데 100 부름)
        if (proposal.path() == ProposalPath.ESCALATION_WALKOUT || proposal.path() == ProposalPath.ESCALATION_WARNING) {
            if (proposal.path() == ProposalPath.ESCALATION_WALKOUT) {
                int repLoss = rng.nextInt(10, 17);
                applyReputationPenalty(player, building, repLoss, lease.getTenantName() + " 역제안 후 무리한 인상 요구로 결렬");
                String message = pickDialogue(lease.getTenantType(), "ESCALATION_WALKOUT", clampedRate, clampedTerm,
                        currentRate, currentTerm, buildingRentAdj, prevLastAsk);
                building.declineSpecialLease();
                return new NegotiationReply(
                        "WALKOUT", true, message,
                        currentRate, lease.getMonthlyRent(), currentTerm,
                        0, 3, "결렬", repLoss, false,
                        "절충안을 무시하고 이전보다 더 높게 요구해 상대방이 분노하며 떠났습니다. (평판 -" + repLoss + ")"
                );
            }
            lease.recordWarningRound(clampedRate, true);
            String message = pickDialogue(lease.getTenantType(), "ESCALATION_WARNING", clampedRate, clampedTerm,
                    currentRate, currentTerm, buildingRentAdj, prevLastAsk);
            return new NegotiationReply(
                    "WARNING", false, message,
                    currentRate, lease.getMonthlyRent(), currentTerm,
                    lease.getRemainingNegotiationRounds(), lease.getMoodLevel(), lease.getMoodLabel(), 0, true,
                    "상대방이 매우 불쾌해하며 월세 " + currentRate + "%를 마지노선으로 선언했습니다."
            );
        }

        // 0-B. 상대가 마지노선을 이미 선언했는데 그 위로 또 요구함
        if (proposal.path() == ProposalPath.RED_LINE_WALKOUT || proposal.path() == ProposalPath.RED_LINE_RISK) {
            if (proposal.path() == ProposalPath.RED_LINE_WALKOUT) {
                int repLoss = rng.nextInt(6, 13);
                applyReputationPenalty(player, building, repLoss, lease.getTenantName() + " 마지노선 무시 요구로 협상 결렬");
                String message = pickDialogue(lease.getTenantType(), "REDLINE_BROKEN_WALKOUT", clampedRate, clampedTerm,
                        currentRate, currentTerm, buildingRentAdj, prevLastAsk);
                building.declineSpecialLease();
                return new NegotiationReply(
                        "WALKOUT", true, message,
                        currentRate, lease.getMonthlyRent(), currentTerm,
                        0, 3, "결렬", repLoss, true,
                        "상대방이 못 박은 마지노선을 크게 넘어 협상이 즉시 결렬되었습니다. (평판 -" + repLoss + ")"
                );
            }
            int breakthroughChance = Math.max(12, Math.min(36, acceptanceChance / 2 + 6));
            if (rng.nextInt(100) < breakthroughChance) {
                lease.applyAcceptedTerms(clampedRate, clampedTerm, 0);
                String message = pickDialogue(lease.getTenantType(), "RELUCTANT_ACCEPTED", clampedRate, clampedTerm,
                        clampedRate, clampedTerm, buildingRentAdj, prevLastAsk);
                return new NegotiationReply(
                        "ACCEPTED", false, message,
                        lease.getRentRatePercent(), lease.getMonthlyRent(), lease.getTermMonths(),
                        0, lease.getMoodLevel(), lease.getMoodLabel(), 0, true,
                        "마지노선을 뚫고 협상이 극적으로 타결되었습니다! 서명 후 도장을 찍어 체결을 완료하세요."
                );
            }
            records.save(new MonthlyRecord(player, RecordType.MOVE_OUT, "임대 협상 종료", null, 0,
                    building.getName(), lease.getTenantName() + " · 마지노선 이견으로 합의 불발"));
            String message = pickDialogue(lease.getTenantType(), "REDLINE_WALKOUT", clampedRate, clampedTerm,
                    currentRate, currentTerm, buildingRentAdj, prevLastAsk);
            building.declineSpecialLease();
            return new NegotiationReply(
                    "WALKOUT", true, message,
                    currentRate, lease.getMonthlyRent(), currentTerm,
                    0, 3, "결렬", 0, true,
                    "상대방이 마지노선을 끝내 양보하지 못해 협상이 종료되었습니다. (평판 변동 없음)"
            );
        }

        // 1. 한 번에 지나치게 무리한 요구 또는 고월세 건물에서 추가 인상 → 경고 없이 즉시 결렬 + 평판 하락
        if (proposal.path() == ProposalPath.IMMEDIATE_WALKOUT) {
            int repLoss = proposal.highRentGreedy() ? rng.nextInt(10, 18) : rng.nextInt(8, 16);
            applyReputationPenalty(player, building, repLoss, lease.getTenantName() + " 무리한 역제안으로 협상 결렬");
            String message = pickDialogue(lease.getTenantType(), "IMMEDIATE_WALKOUT", clampedRate, clampedTerm,
                    currentRate, currentTerm, buildingRentAdj, prevLastAsk);
            building.declineSpecialLease();
            return new NegotiationReply(
                    "WALKOUT", true, message,
                    currentRate, lease.getMonthlyRent(), currentTerm,
                    0, 3, "결렬", repLoss, redLineActive,
                    "무리한 요구로 상대방이 불쾌해하며 떠났습니다. (평판 -" + repLoss + ")"
            );
        }

        int roll = rng.nextInt(100);
        // 2. 수락 → 조건 합의 완료, 추가 역제안 종료
        if (roll < acceptanceChance) {
            lease.applyAcceptedTerms(clampedRate, clampedTerm, conceded ? -1 : 0);
            String outcomeKey = stubbornHold ? "STUBBORN_ACCEPTED"
                    : (conceded ? "CONCESSION_ACCEPTED" : "ACCEPTED");
            String message = pickDialogue(lease.getTenantType(), outcomeKey, clampedRate, clampedTerm,
                    clampedRate, clampedTerm, buildingRentAdj, prevLastAsk);
            String sysNote = stubbornHold
                    ? "끈질긴 협상 끝에 상대방이 결국 조건을 수용했습니다! 서명 후 도장을 찍어 체결을 완료하세요."
                    : (conceded
                        ? "한 발 양보하신 덕분에 분위기가 풀리며 협상이 타결되었습니다! 서명 후 도장을 찍어 체결을 완료하세요."
                        : "협상 타결! 합의된 조건으로 계약서가 업데이트되었습니다. 서명 후 도장을 찍어 체결을 완료하세요.");
            return new NegotiationReply(
                    "ACCEPTED", false, message,
                    lease.getRentRatePercent(), lease.getMonthlyRent(), lease.getTermMonths(),
                    0, lease.getMoodLevel(), lease.getMoodLabel(), 0, lease.isRedLineDeclared(),
                    sysNote
            );
        }

        // 3. 절충안 역제안 / 마지노선 선언 (불쾌 상태라도 양보 제안을 했다면 분위기 완화 + 절충 가능)
        if ((lease.getMoodLevel() < 2 || conceded) && lease.getRemainingNegotiationRounds() > 1 && roll < acceptanceChance + 36) {
            int midTerm = Math.max(3, Math.min(24, (currentTerm + clampedTerm) / 2));
            boolean holdCurrentLine = (meetInMiddle || stubbornHold) && clampedRate - currentRate <= 2 && rng.nextInt(100) < 55;
            int midRate;
            if (holdCurrentLine) {
                midRate = currentRate;
            } else {
                int rawMid = (currentRate + clampedRate) / 2;
                if (rawMid == currentRate && clampedRate > currentRate) {
                    rawMid = currentRate + 1;
                }
                midRate = clampedRate > currentRate ? Math.min(Math.max(currentRate, effectiveMaxRate), rawMid) : rawMid;
            }
            boolean declareRedLine = holdCurrentLine
                    || (midRate >= effectiveMaxRate && clampedRate > currentRate)
                    || (lease.getRemainingNegotiationRounds() == 2 && rng.nextInt(100) < 45);
            int moodDelta = conceded ? -1 : (stubbornHold ? 1 : (lease.getMoodLevel() == 0 ? 1 : 0));
            lease.applyNegotiatedTerms(midRate, midTerm, moodDelta, clampedRate, declareRedLine);

            String outcomeKey;
            String sysNote;
            if (holdCurrentLine) {
                outcomeKey = "HOLD_LINE";
                sysNote = "상대방이 월세 " + midRate + "%를 최종 마지노선으로 고수하며 한 번 더 부탁했습니다.";
            } else if (declareRedLine) {
                outcomeKey = "REDLINE_COMPROMISE";
                sysNote = "상대방이 절충안(월세 " + midRate + "% · " + midTerm + "개월)을 제시하며 마지노선을 선언했습니다.";
            } else if (conceded) {
                outcomeKey = "CONCESSION_COMPROMISE";
                sysNote = "양보 제안으로 분위기가 누그러졌습니다. 절충안(월세 " + midRate + "% · " + midTerm + "개월)을 제시했습니다.";
            } else {
                outcomeKey = "COMPROMISE";
                sysNote = "상대방이 절충안(월세 " + midRate + "% · " + midTerm + "개월)을 역제안했습니다. 그대로 수락하거나 다시 조율해 보세요.";
            }
            String message = pickDialogue(lease.getTenantType(), outcomeKey, clampedRate, clampedTerm,
                    midRate, midTerm, buildingRentAdj, prevLastAsk);
            return new NegotiationReply(
                    "COMPROMISE", false, message,
                    lease.getRentRatePercent(), lease.getMonthlyRent(), lease.getTermMonths(),
                    lease.getRemainingNegotiationRounds(), lease.getMoodLevel(), lease.getMoodLabel(), 0,
                    lease.isRedLineDeclared(), sysNote
            );
        }

        // 4. 경고(불쾌) — 아직 불쾌가 아니고 라운드가 남아있을 때
        if (lease.getMoodLevel() < 2 && lease.getRemainingNegotiationRounds() > 1) {
            boolean declareRedLine = currentRate >= effectiveMaxRate || lease.getRemainingNegotiationRounds() == 2;
            lease.recordWarningRound(clampedRate, declareRedLine);
            String message = pickDialogue(lease.getTenantType(), "WARNING", clampedRate, clampedTerm,
                    currentRate, currentTerm, buildingRentAdj, prevLastAsk);
            String sysNote = declareRedLine
                    ? "상대방이 불쾌해하며 월세 " + currentRate + "%를 마지노선으로 그었습니다. 한 발 양보하거나 현재 조건으로 마무리하세요."
                    : "상대방이 불쾌해하고 있습니다. 한 발 양보해 타협하거나, 무리한 요구를 멈추지 않으면 협상이 결렬됩니다.";
            return new NegotiationReply(
                    "WARNING", false, message,
                    currentRate, lease.getMonthlyRent(), currentTerm,
                    lease.getRemainingNegotiationRounds(), lease.getMoodLevel(), lease.getMoodLabel(), 0,
                    lease.isRedLineDeclared(), sysNote
            );
        }

        // 5. 결렬: 무리한 요구가 누적된 경우에만 평판 하락, 정상 협상 끝 결렬은 평판 감소 없음
        int repLoss = 0;
        String message;
        String sysNote;
        if (proposal.rudeDemand()) {
            repLoss = rng.nextInt(5, 11);
            applyReputationPenalty(player, building, repLoss, lease.getTenantName() + " 무리한 협상 반복으로 결렬");
            message = pickDialogue(lease.getTenantType(), "WALKOUT", clampedRate, clampedTerm,
                    currentRate, currentTerm, buildingRentAdj, prevLastAsk);
            sysNote = "무리한 요구가 이어져 협상이 결렬되었습니다. (평판 -" + repLoss + ")";
        } else if (stubbornHold) {
            records.save(new MonthlyRecord(player, RecordType.MOVE_OUT, "임대 협상 종료", null, 0,
                    building.getName(), lease.getTenantName() + " · 조건 고수로 합의 불발"));
            message = pickDialogue(lease.getTenantType(), "STUBBORN_WALKOUT", clampedRate, clampedTerm,
                    currentRate, currentTerm, buildingRentAdj, prevLastAsk);
            sysNote = "양측 입장이 평행선을 달려 협상이 종료되었습니다. (평판 변동 없음)";
        } else {
            records.save(new MonthlyRecord(player, RecordType.MOVE_OUT, "임대 협상 종료", null, 0,
                    building.getName(), lease.getTenantName() + " · 조건 이견으로 합의 불발"));
            message = pickDialogue(lease.getTenantType(), "POLITE_WALKOUT", clampedRate, clampedTerm,
                    currentRate, currentTerm, buildingRentAdj, prevLastAsk);
            sysNote = "조건이 맞지 않아 아쉽게 협상이 결렬되었습니다. (평판 변동 없음)";
        }
        building.declineSpecialLease();
        return new NegotiationReply(
                "WALKOUT", true, message,
                currentRate, lease.getMonthlyRent(), currentTerm,
                0, 3, "결렬", repLoss, lease.isRedLineDeclared(),
                sysNote
        );
    }

    @Transactional
    public String respond(long playerId, long buildingId, int expiresDay, boolean accept, boolean signed) {
        Player player = players.findByIdForUpdate(playerId).orElseThrow();
        var building = ownedBuilding(player, buildingId).orElse(null);
        if (building == null || !building.hasSpecialLeaseOffer(player.getElapsedDays())
                || building.getSpecialLease().getExpiresDay() != expiresDay) return "응답할 수 있는 제안이 없습니다";
        if (!accept) {
            SpecialLease lease = building.getSpecialLease();
            if (lease.isNegotiationAgreed()) {
                int repLoss = ThreadLocalRandom.current().nextInt(12, 21);
                applyReputationPenalty(player, building, repLoss, lease.getTenantName() + " 합의 후 일방 거절(농락)로 신뢰 추락");
                building.declineSpecialLease();
                return "합의된 계약을 일방 파기하여 상대방이 농락당했다고 분노했습니다 (평판 -" + repLoss + ")";
            }
            building.declineSpecialLease();
            return "특수임대 제안을 거절했습니다 · 일반 입주 재개";
        }
        if (!signed) return "계약서에 먼저 서명하세요";
        if (!eligible(player, building)) return "현재 이 건물에서는 계약할 수 없습니다";

        SpecialLease lease = building.getSpecialLease();
        building.acceptSpecialLease(player.getElapsedDays());

        int repBonus = lease.getSigningReputationBonus();
        player.addReputation(repBonus);
        player.updateTitle(reputation.currentTier(player.getReputation(), !player.isEmployed()).title());

        StringBuilder notice = new StringBuilder("특수임대 계약 체결 · ")
                .append(building.getName())
                .append(" (").append(lease.getTenantName())
                .append(" · ").append(lease.getRentRatePercent()).append("% · ").append(lease.getTermMonths()).append("개월")
                .append(" · 평판 +").append(repBonus);

        if (lease.getUpfrontMonths() > 0) {
            long upfrontGross = lease.getUpfrontGrossAmount();
            long operatingCost = EconomyBalanceRules.rentOperatingCost(upfrontGross);
            long upfrontNet = upfrontGross - operatingCost;
            player.addMonthlyRentIncome(upfrontNet);
            building.addYearRent(upfrontNet);
            records.save(new MonthlyRecord(player, RecordType.RENT_INCOME, "특수임대 선금 수령", upfrontNet, repBonus,
                    building.getName(), lease.getTenantName() + " · " + lease.getUpfrontMonths() + "개월분 선지급 (운영비 차감)"));
            notice.append(" · 선금 즉시 입금");
        } else {
            records.save(new MonthlyRecord(player, RecordType.MOVE_IN, "특수임대 계약 체결", null, repBonus,
                    building.getName(), lease.getTenantName() + " · " + lease.getRentRatePercent() + "% · " + lease.getTermMonths() + "개월"));
        }
        notice.append(")");
        return notice.toString();
    }

    private int negotiationBonusPercent(Player player, OwnedBuilding building, int secretaryBonus) {
        int remodelBonus = building.getRemodelLevel() * 3;
        int repBonus = player.getReputation() >= 15_000 ? 8 : (player.getReputation() >= 5_000 ? 4 : 0);
        return Math.min(18, secretaryBonus + remodelBonus + repBonus);
    }

    private ProposalAssessment assessProposal(Player player, OwnedBuilding building, int rate, int term) {
        SpecialLease lease = building.getSpecialLease();
        rate = Math.max(60, Math.min(130, rate));
        term = Math.max(3, Math.min(24, term));
        int currentRate = lease.getRentRatePercent();
        int lastAsk = lease.getLastProposedRentRate();
        int rentJump = rate - currentRate;
        int rentAdjustment = building.getRentAdjustmentPercent();
        boolean countered = lease.isCounteredByTenant();
        boolean hold = countered && rate == lastAsk && rentJump > 0;
        boolean middle = countered && rate < lastAsk && rentJump > 0;
        boolean conceded = middle || (lease.getMoodLevel() > 0 && (rate <= lastAsk - 2 || rentJump < 0));
        int maxRate = lease.getMaxAcceptableRate()
                - (rentAdjustment >= 10 ? 2 : (rentAdjustment >= 5 ? 1 : 0))
                + (SpecialLease.TYPE_ENTERPRISE.equals(lease.getTenantType()) && term > lease.getInitialTermMonths() ? 1 : 0);
        int bonus = negotiationBonusPercent(player, building, buildSecretaryHint(player, building, lease).bonusPercent());
        int chance = computeAcceptanceChance(lease, rate, term, bonus, rentAdjustment, conceded, middle, hold, maxRate);
        boolean highRent = rentAdjustment >= 15 && rentJump >= 6 || rentAdjustment >= 10 && rentJump >= 10;
        boolean rude = !conceded && !hold && lease.getMoodLevel() >= 2 && (rentJump >= 6 || rentAdjustment >= 10);
        ProposalPath path = ProposalPath.NORMAL;
        if (countered && rate > lastAsk) {
            path = rate - lastAsk >= 3 || lease.getMoodLevel() >= 2 || lease.getRemainingNegotiationRounds() <= 1
                    ? ProposalPath.ESCALATION_WALKOUT : ProposalPath.ESCALATION_WARNING;
        } else if (lease.isRedLineDeclared() && rentJump > 0) {
            path = rentJump >= 3 ? ProposalPath.RED_LINE_WALKOUT : ProposalPath.RED_LINE_RISK;
        } else if (!conceded && (rentJump >= 14 || highRent || chance < 16)) {
            path = ProposalPath.IMMEDIATE_WALKOUT;
        }
        return new ProposalAssessment(path, chance, maxRate, middle, hold, conceded, highRent, rude);
    }

    private enum ProposalPath { NORMAL, ESCALATION_WALKOUT, ESCALATION_WARNING, RED_LINE_WALKOUT, RED_LINE_RISK, IMMEDIATE_WALKOUT }

    private enum NegotiationRisk { IMMEDIATE_WALKOUT, WARNING, RED_LINE_RISK, REPUTATION_RISK, LIKELY, UNCERTAIN, DIFFICULT }

    private record ProposalAssessment(ProposalPath path, int acceptanceChance, int effectiveMaxRate,
                                      boolean meetInMiddle, boolean stubbornHold, boolean conceded,
                                      boolean highRentGreedy, boolean rudeDemand) {
        NegotiationRisk risk() {
            return switch (path) {
                case ESCALATION_WALKOUT, RED_LINE_WALKOUT, IMMEDIATE_WALKOUT -> NegotiationRisk.IMMEDIATE_WALKOUT;
                case ESCALATION_WARNING -> NegotiationRisk.WARNING;
                case RED_LINE_RISK -> NegotiationRisk.RED_LINE_RISK;
                case NORMAL -> rudeDemand ? NegotiationRisk.REPUTATION_RISK
                        : acceptanceChance >= 68 ? NegotiationRisk.LIKELY
                        : acceptanceChance >= 45 ? NegotiationRisk.UNCERTAIN : NegotiationRisk.DIFFICULT;
            };
        }
    }

    private int computeAcceptanceChance(SpecialLease lease, int proposedRate, int proposedTerm,
                                        int playerBonus, int buildingRentAdj, boolean conceded,
                                        boolean meetInMiddle, boolean stubbornHold, int effectiveMaxRate) {
        int rateDeltaFromInitial = proposedRate - lease.getInitialRentRatePercent();
        int termDeltaFromInitial = proposedTerm - lease.getInitialTermMonths();

        double chance = 68.0;
        if (rateDeltaFromInitial > 0) {
            int mild = Math.min(6, rateDeltaFromInitial);
            int steep = Math.max(0, rateDeltaFromInitial - 6);
            chance -= mild * 5.5 + steep * 8.0;
        } else if (rateDeltaFromInitial < 0) {
            chance += Math.min(18.0, -rateDeltaFromInitial * 3.0);
        }

        if (proposedRate > effectiveMaxRate) {
            chance -= (proposedRate - effectiveMaxRate) * 6.5;
        }

        if (buildingRentAdj > 0) {
            chance -= buildingRentAdj * 1.6;
        } else if (buildingRentAdj < 0) {
            chance += Math.min(12.0, -buildingRentAdj * 0.6);
        }

        if (SpecialLease.TYPE_ENTERPRISE.equals(lease.getTenantType())) {
            chance += (termDeltaFromInitial / 3.0) * 4.0;
        } else if (SpecialLease.TYPE_STARTUP.equals(lease.getTenantType())) {
            chance -= Math.abs(termDeltaFromInitial / 3.0) * 3.5;
        } else {
            chance += termDeltaFromInitial >= 0 ? (termDeltaFromInitial / 3.0) * 2.0 : (termDeltaFromInitial / 3.0) * 3.5;
        }

        int effectiveMood = conceded ? Math.max(0, lease.getMoodLevel() - 1) : lease.getMoodLevel();
        chance -= effectiveMood * 13.0;
        if (meetInMiddle) {
            chance += 10.0;
        } else if (conceded) {
            chance += 6.0;
        }
        if (stubbornHold) {
            chance -= 6.0;
        }
        chance += playerBonus;
        return (int) Math.max(5, Math.min(90, Math.round(chance)));
    }

    @Transactional
    public AcceptReply acceptAjax(long playerId, long buildingId, int expiresDay, boolean signed) {
        Player player = players.findByIdForUpdate(playerId).orElseThrow();
        var building = ownedBuilding(player, buildingId).orElse(null);
        if (building == null || !building.hasSpecialLeaseOffer(player.getElapsedDays())
                || building.getSpecialLease().getExpiresDay() != expiresDay) {
            return AcceptReply.error("응답할 수 있는 제안이 없습니다");
        }
        if (!signed) return AcceptReply.error("계약서에 먼저 서명하세요");
        if (!eligible(player, building)) return AcceptReply.error("현재 이 건물에서는 계약할 수 없습니다");

        SpecialLease lease = building.getSpecialLease();
        String tenantName = lease.getTenantName();
        int rentRate = lease.getRentRatePercent();
        long monthlyRent = lease.getMonthlyRent();
        int termMonths = lease.getTermMonths();
        int repBonus = lease.getSigningReputationBonus();
        int upfrontMonths = lease.getUpfrontMonths();
        long upfrontNet = 0L;

        building.acceptSpecialLease(player.getElapsedDays());
        player.addReputation(repBonus);
        player.updateTitle(reputation.currentTier(player.getReputation(), !player.isEmployed()).title());

        if (upfrontMonths > 0) {
            long upfrontGross = lease.getUpfrontGrossAmount();
            long operatingCost = EconomyBalanceRules.rentOperatingCost(upfrontGross);
            upfrontNet = upfrontGross - operatingCost;
            player.addMonthlyRentIncome(upfrontNet);
            building.addYearRent(upfrontNet);
            records.save(new MonthlyRecord(player, RecordType.RENT_INCOME, "특수임대 선금 수령", upfrontNet, repBonus,
                    building.getName(), tenantName + " · " + upfrontMonths + "개월분 선지급 (운영비 차감)"));
        } else {
            records.save(new MonthlyRecord(player, RecordType.MOVE_IN, "특수임대 계약 체결", null, repBonus,
                    building.getName(), tenantName + " · " + rentRate + "% · " + termMonths + "개월"));
        }
        return new AcceptReply(true, "", building.getName(), tenantName, rentRate, monthlyRent, termMonths, repBonus, upfrontMonths, upfrontNet);
    }

    @Transactional
    public DeclineReply declineAjax(long playerId, long buildingId, int expiresDay) {
        Player player = players.findByIdForUpdate(playerId).orElseThrow();
        var building = ownedBuilding(player, buildingId).orElse(null);
        if (building == null || !building.hasSpecialLeaseOffer(player.getElapsedDays())
                || building.getSpecialLease().getExpiresDay() != expiresDay) {
            return DeclineReply.error("응답할 수 있는 제안이 없습니다");
        }
        SpecialLease lease = building.getSpecialLease();
        if (lease.isNegotiationAgreed()) {
            int repLoss = ThreadLocalRandom.current().nextInt(12, 21);
            String message = pickMockedDeclineDialogue(lease.getTenantType(), lease.getRentRatePercent(), lease.getTermMonths());
            applyReputationPenalty(player, building, repLoss, lease.getTenantName() + " 합의 후 일방 거절(농락)로 신뢰 추락");
            building.declineSpecialLease();
            return new DeclineReply(
                    true, "", true, message, repLoss,
                    "합의된 계약을 일방적으로 파기하여 상대방이 농락당했다고 분노했습니다. (평판 -" + repLoss + ")"
            );
        }
        building.declineSpecialLease();
        return new DeclineReply(true, "", false, "", 0, "특수임대 제안을 거절했습니다 · 일반 입주 재개");
    }

    private SecretaryHint buildSecretaryHint(Player player, OwnedBuilding building, SpecialLease lease) {
        int rentAdj = building.getRentAdjustmentPercent();
        String highRentNote = rentAdj >= 10
                ? " 참고로 기본 월세가 이미 +" + rentAdj + "% 높게 잡혀 있어 상대가 가격에 예민할 수 있어요."
                : "";
        Optional<OwnedSecretary> assigned = secretaryOperations.assignedSecretary(player, building.getCity());
        if (assigned.isEmpty()) {
            if (propertyManagers.findByPlayerAndCity(player, building.getCity()).isPresent()) {
                String managerAdvice = switch (lease.getTenantType()) {
                    case SpecialLease.TYPE_ENTERPRISE -> "전담 관리직원 자문: 대기업은 장기 계약을 선호합니다. 기간을 늘리면서 소폭 인상을 노려볼 만합니다." + highRentNote;
                    case SpecialLease.TYPE_CONSULTING -> "전담 관리직원 자문: 컨설팅 법인은 월세 조건이 준수한 대신 퇴실 시 시설 마모(노후 +90일)가 남습니다." + highRentNote;
                    default -> "전담 관리직원 자문: 스타트업은 이미 프리미엄 월세라 과한 요구는 즉시 결렬될 수 있습니다." + highRentNote;
                };
                return new SecretaryHint(true, building.getCity() + " 전담 관리직원", "", 6, managerAdvice);
            }
            return new SecretaryHint(false, "", "", 0, "");
        }
        OwnedSecretary sec = assigned.get();
        var profile = secretaryProfiles.presentations(player.getId()).stream()
                .filter(presentation -> presentation.key().equals(sec.getSecretaryKey())).findFirst().orElseThrow();
        String name = profile.name() + " 비서";
        String img = profile.imagePath();
        int bonus = Math.min(12, (int) Math.round(sec.getAffinity() * 0.4));

        String advice;
        if (lease.getMoodLevel() >= 2) {
            advice = "대표님, 상대 담당자 표정이 상당히 굳었습니다. 지금 조건에서 마무리하시거나 욕심을 줄이시는 게 안전해요!";
        } else if (SpecialLease.TYPE_ENTERPRISE.equals(lease.getTenantType())) {
            advice = "대기업 총무팀은 장기 계약을 선호해요. 기간을 3개월 늘려주면서 월세를 +4~6% 올려 부르면 승산이 높습니다!" + highRentNote;
        } else if (SpecialLease.TYPE_CONSULTING.equals(lease.getTenantType())) {
            advice = "컨설팅 법인은 월세 수준이 꽤 괜찮은 편이에요. 다만 프로젝트 인원이 잦아 퇴실 시 노후가 90일 빨라집니다. +2~4% 선이 적당해요!" + highRentNote;
        } else {
            advice = "스타트업은 이미 프리미엄 월세를 부른 상태라 욕심을 크게 내면 바로 돌아설 수 있어요. +2~4% 정도가 적당해 보입니다!" + highRentNote;
        }
        return new SecretaryHint(true, name, img, bonus, advice);
    }

    private void applyReputationPenalty(Player player, OwnedBuilding building, int loss, String memo) {
        player.addReputation(-loss);
        player.updateTitle(reputation.currentTier(player.getReputation(), !player.isEmployed()).title());
        records.save(new MonthlyRecord(player, RecordType.MOVE_OUT, "임대 협상 결렬", null, -loss, building.getName(), memo));
    }

    private String pickIntroDialogue(SpecialLease lease, OwnedBuilding building) {
        var rng = ThreadLocalRandom.current();
        int rentAdj = building.getRentAdjustmentPercent();
        if (lease.isRenewalOffer()) {
            if (rentAdj >= 10) {
                List<String> highRenewal = List.of(
                        "솔직히 기본 월세가 주변보다 +" + rentAdj + "% 높게 잡혀 있어 내부 고민이 많았습니다만, 그동안 만족도가 높아 월세 " + lease.getRentRatePercent() + "% · " + lease.getTermMonths() + "개월 연장을 제안드립니다.",
                        "월세 수준이 다소 부담되는 편이지만 이사 비용과 편의성을 고려해 재계약을 결정했습니다. 월세 " + lease.getRentRatePercent() + "%로 " + lease.getTermMonths() + "개월 연장 어떠신가요?",
                        "시세 대비 월세가 높은 건 알지만 임직원 만족도가 커서 계속 머물고 싶습니다. 월세 " + lease.getRentRatePercent() + "% · " + lease.getTermMonths() + "개월로 연장 검토 부탁드립니다."
                );
                return highRenewal.get(rng.nextInt(highRenewal.size()));
            }
            List<String> lines = List.of(
                    "지난 기간 동안 " + building.getName() + " 시설을 아주 만족스럽게 이용했습니다. 월세 " + lease.getRentRatePercent() + "% 조건으로 " + lease.getTermMonths() + "개월 연장 계약 제안드립니다.",
                    "저희 임직원들 평가가 워낙 좋아서 재계약을 희망합니다. 기존보다 올려서 월세 " + lease.getRentRatePercent() + "%로 " + lease.getTermMonths() + "개월 더 함께하시죠.",
                    "이사 번거로움 없이 계속 머물고 싶습니다. 감사하는 마음으로 월세 " + lease.getRentRatePercent() + "% · " + lease.getTermMonths() + "개월 연장안을 가져왔습니다."
            );
            return lines.get(rng.nextInt(lines.size()));
        }
        if (rentAdj >= 10) {
            List<String> highRentLines = switch (lease.getTenantType()) {
                case SpecialLease.TYPE_ENTERPRISE -> List.of(
                        "안녕하세요, " + lease.getTenantName() + " " + lease.getRepresentativeLabel() + "입니다. " + building.getName() + " 입지는 좋은데 기본 월세가 시세보다 +" + rentAdj + "%나 높게 책정되어 있더군요. 수리비 면제 조건으로 월세 " + lease.getRentRatePercent() + "% · " + lease.getTermMonths() + "개월 제안드립니다.",
                        "반갑습니다. 임원 사택 후보로 검토 중인데 솔직히 월세가 주변 대비 꽤 비싼 편이네요. 저희가 수리를 전담하는 조건으로 월세 " + lease.getRentRatePercent() + "%에 " + lease.getTermMonths() + "개월 진행할 수 있을까요?",
                        "본사 총무팀 기준 단가보다 기본 월세가 +" + rentAdj + "% 높은 매물이라 품의 올리기가 쉽지 않았습니다. " + lease.getTermMonths() + "개월 장기·수리 면제 조건으로 월세 " + lease.getRentRatePercent() + "% 제안드립니다."
                );
                case SpecialLease.TYPE_CONSULTING -> List.of(
                        "안녕하세요, 에이펙스 파트너스 " + lease.getRepresentativeLabel() + "입니다. 기본 월세가 시세보다 +" + rentAdj + "% 높아서 부담이 크지만, 급한 프로젝트라 월세 " + lease.getRentRatePercent() + "% · " + lease.getTermMonths() + "개월 제안드립니다.",
                        "반갑습니다. 주변 시세보다 월세가 꽤 높게 올라와 있더군요. 그래도 입지가 딱 맞아 월세 " + lease.getRentRatePercent() + "% · " + lease.getTermMonths() + "개월로 맞춰보고 싶습니다.",
                        "파트너 회의에서도 월세가 너무 높다는 지적이 많았습니다. 다만 프로젝트 거점이 급해 월세 " + lease.getRentRatePercent() + "% · " + lease.getTermMonths() + "개월 제안서를 가져왔습니다."
                );
                default -> List.of(
                        "안녕하세요! 넥스트웨이브 랩스 " + lease.getRepresentativeLabel() + "입니다. 와… 여기 기본 월세가 이미 시세보다 +" + rentAdj + "%나 높네요! 그래도 합숙 공간이 급해서 월세 " + lease.getRentRatePercent() + "% · " + lease.getTermMonths() + "개월 맞춰보겠습니다.",
                        "반갑습니다 대표님! 기본 월세가 꽤 세서 재무팀이 깜짝 놀랐습니다 ㅎㅎ 그래도 위치가 딱이라 월세 " + lease.getRentRatePercent() + "%에 " + lease.getTermMonths() + "개월 진행해 보고 싶어요!",
                        "주변보다 월세가 높게 잡혀 있어서 솔직히 예산이 빠듯합니다. 그래도 프리미엄 조건으로 월세 " + lease.getRentRatePercent() + "% · " + lease.getTermMonths() + "개월 바로 제안드립니다!"
                );
            };
            return highRentLines.get(rng.nextInt(highRentLines.size()));
        }
        if (rentAdj >= 5) {
            List<String> mildHighLines = switch (lease.getTenantType()) {
                case SpecialLease.TYPE_ENTERPRISE -> List.of(
                        "안녕하세요, " + lease.getTenantName() + " " + lease.getRepresentativeLabel() + "입니다. 월세가 시세보다 살짝 높은 편이지만 입지가 마음에 들어 수리 면제 조건으로 월세 " + lease.getRentRatePercent() + "% · " + lease.getTermMonths() + "개월 제안드립니다.",
                        "반갑습니다. 기본 월세가 약간 높은 감은 있으나 " + lease.getTermMonths() + "개월 안정 임차·수리 자체 부담 조건으로 월세 " + lease.getRentRatePercent() + "% 검토 부탁드립니다."
                );
                case SpecialLease.TYPE_CONSULTING -> List.of(
                        "안녕하세요, 에이펙스 파트너스 " + lease.getRepresentativeLabel() + "입니다. 월세가 주변보다 조금 높긴 하지만 프로젝트 거점으로 적합해 월세 " + lease.getRentRatePercent() + "% · " + lease.getTermMonths() + "개월 어떠신가요?",
                        "반갑습니다. 시세 대비 월세가 약간 높은 매물이지만 파견팀이 바로 쓸 수 있어 월세 " + lease.getRentRatePercent() + "% · " + lease.getTermMonths() + "개월 제안드립니다."
                );
                default -> List.of(
                        "안녕하세요! 넥스트웨이브 랩스 " + lease.getRepresentativeLabel() + "입니다. 기본 월세가 살짝 높긴 하지만 합숙 공간으로 딱이라 월세 " + lease.getRentRatePercent() + "% · " + lease.getTermMonths() + "개월 제안드려요!",
                        "반갑습니다 대표님! 월세가 시세보다 조금 높게 잡혀 있네요. 그래도 프리미엄 월세 " + lease.getRentRatePercent() + "%로 " + lease.getTermMonths() + "개월 진행하고 싶습니다!"
                );
            };
            return mildHighLines.get(rng.nextInt(mildHighLines.size()));
        }
        List<String> lines = switch (lease.getTenantType()) {
            case SpecialLease.TYPE_ENTERPRISE -> List.of(
                    "안녕하세요, " + lease.getTenantName() + " " + lease.getRepresentativeLabel() + "입니다. 임원 사택으로 " + withJosa(building.getName(), "을", "를") + " 검토 중입니다. 수리는 저희가 자체 부담하는 조건으로 월세 " + lease.getRentRatePercent() + "% · " + lease.getTermMonths() + "개월 제안드립니다.",
                    "반갑습니다. 태성그룹 파견 임원 숙소로 입지가 딱 맞더군요. 시설 관리·수리 부담 없이 " + lease.getTermMonths() + "개월 안정적으로 계약하고 싶습니다. 월세는 " + lease.getRentRatePercent() + "%로 맞춰 주실 수 있을까요?",
                    "본사 총무팀에서 장기 임차할 건물을 찾고 있었습니다. " + lease.getTermMonths() + "개월간 공실·수리 걱정 없이 깔끔하게 쓰겠습니다. 월세 " + lease.getRentRatePercent() + "% 조건 검토 부탁드립니다."
            );
            case SpecialLease.TYPE_CONSULTING -> List.of(
                    "안녕하세요, 에이펙스 파트너스 " + lease.getRepresentativeLabel() + "입니다. 프로젝트 파견팀 거점이 급히 필요합니다. 월세 " + lease.getRentRatePercent() + "% · " + lease.getTermMonths() + "개월 어떠신가요? 팀 출입이 잦아 시설 사용감은 조금 남을 수 있습니다.",
                    "반갑습니다! 글로벌 프로젝트 기간 동안 쓸 깔끔한 거점을 찾고 있습니다. 예산은 넉넉한 편이라 월세 " + lease.getRentRatePercent() + "%에 " + lease.getTermMonths() + "개월 바로 진행하시죠.",
                    "외국계 컨설팅 법인이라 결제가 확실합니다. 월세 " + lease.getRentRatePercent() + "% · " + lease.getTermMonths() + "개월 조건으로 제안서 올려드립니다."
            );
            default -> List.of(
                    "안녕하세요! 넥스트웨이브 랩스 " + lease.getRepresentativeLabel() + "입니다. 신규 서비스 런칭 전 합숙 공간이 급해서 시세보다 높은 월세 " + lease.getRentRatePercent() + "%를 드릴게요! 대신 인원이 좀 많아서 시설을 활발하게 쓸 것 같습니다.",
                    "반갑습니다 대표님! 투자 유치 직후라 예산은 넉넉합니다. 월세 " + lease.getRentRatePercent() + "% 프리미엄으로 " + lease.getTermMonths() + "개월 바로 계약하고 싶습니다. 야근·합숙이 잦은 점만 양해 부탁드려요!",
                    "개발팀 전원 합숙 프로젝트라 " + withJosa(building.getName(), "이", "가") + " 딱입니다. 월세 " + lease.getRentRatePercent() + "%로 후하게 맞춰드릴 테니 " + lease.getTermMonths() + "개월 계약 진행하시죠!"
            );
        };
        return lines.get(rng.nextInt(lines.size()));
    }

    private static String withJosa(String word, String withBatchim, String withoutBatchim) {
        if (word == null || word.isBlank()) {
            return "";
        }
        String trimmed = word.trim();
        char last = trimmed.charAt(trimmed.length() - 1);
        if (last >= 0xAC00 && last <= 0xD7A3) {
            boolean hasBatchim = (last - 0xAC00) % 28 != 0;
            return trimmed + (hasBatchim ? withBatchim : withoutBatchim);
        }
        return trimmed + withBatchim;
    }

    private String pickDialogue(String tenantType, String outcome, int reqRate, int reqTerm,
                                int finalRate, int finalTerm, int buildingRentAdj, int prevAsk) {
        var rng = ThreadLocalRandom.current();
        boolean highBaseRent = buildingRentAdj >= 5;
        List<String> pool = switch (outcome) {
            case "ESCALATION_WALKOUT" -> List.of(
                    "아니, 방금 월세 " + finalRate + "%로 절충안을 드렸는데 아까 부르셨던 " + prevAsk + "%보다 더 높은 " + reqRate + "%를 요구하신다고요?! 저희를 놀리시는 겁니까? 협상 끝입니다!",
                    "절충하자고 한 발 다가갔더니 오히려 값을 더 올려 부르시네요! 이런 식으로 사람 기만하는 임대인과는 절대 거래 못 합니다.",
                    "방금 전보다 더 비싼 " + reqRate + "%라니… 장난치시는 건가요? 시간 낭비했습니다. 업계에 그대로 전하겠습니다!"
            );
            case "ESCALATION_WARNING" -> List.of(
                    "잠깐만요, 방금 " + finalRate + "%로 조율 중이었는데 오히려 아까(" + prevAsk + "%)보다 높여 부르시면 어떡합니까? 월세 " + finalRate + "%가 저희 최종 마지노선입니다.",
                    "분위기가 확 식네요… 절충안을 드렸는데 더 올리시다니 당황스럽습니다. 저희는 월세 " + finalRate + "% 이상은 절대 어렵습니다."
            );
            case "REDLINE_BROKEN_WALKOUT" -> List.of(
                    "분명히 월세 " + finalRate + "%가 저희 최종 마지노선이라고 못 박아 말씀드렸는데 " + reqRate + "%를 부르시네요. 대화가 안 통하는 분이군요, 철수하겠습니다.",
                    "마지노선까지 솔직히 열어드렸는데 그걸 무시하고 " + reqRate + "%를 요구하시니 더 볼 것도 없습니다. 계약은 없던 일로 하죠."
            );
            case "RELUCTANT_ACCEPTED" -> List.of(
                    "하… 마지노선까지 뚫고 나오시다니 대표님 정말 대단하시네요. 좋습니다, 이번 한 번만 본사 예외 승인을 받아보겠습니다. 월세 " + finalRate + "% · " + finalTerm + "개월로 가시죠!",
                    "정말 완고하시네요… 여기 입지가 아니면 절대 안 받을 조건인데 어쩔 수 없죠. 월세 " + finalRate + "% · " + finalTerm + "개월로 두 손 들었습니다!"
            );
            case "REDLINE_WALKOUT" -> List.of(
                    "아쉽지만 월세 " + finalRate + "%가 정말 저희가 낼 수 있는 마지막 선이었습니다. 그 이상은 결재가 절대 나지 않아 정중히 철수하겠습니다.",
                    "대표님 뜻은 알겠지만 마지노선은 저희도 어쩔 수가 없습니다. 좋은 매물 잘 봤습니다, 다음에 기회가 되면 뵙겠습니다."
            );
            case "STUBBORN_ACCEPTED" -> List.of(
                    "와… 정말 완고하시네요! 끝까지 " + finalRate + "%를 굽히지 않으시니 어쩔 수 없죠. 대표님 고집에 졌습니다, 월세 " + finalRate + "% · " + finalTerm + "개월로 수락하겠습니다!",
                    "단호하시네요 ㅎㅎ 저희도 이 건물이 꼭 필요해서 결국 대표님 조건(" + finalRate + "% · " + finalTerm + "개월)을 수용하겠습니다. 바로 서명하시죠!",
                    "알겠습니다, 한 치도 물러서지 않으시니 저희가 맞추겠습니다. 월세 " + finalRate + "% · " + finalTerm + "개월로 계약서 수정했습니다."
            );
            case "STUBBORN_WALKOUT" -> List.of(
                    "끝까지 월세 " + reqRate + "%를 고수하시니 저희도 더는 방법이 없네요. 정말 완고하시군요… 아쉽지만 다른 건물을 알아보겠습니다.",
                    "양쪽 입장이 한 치도 좁혀지지 않네요. " + finalRate + "% 이상은 어려워서 여기서 정중히 마무리하겠습니다."
            );
            case "HOLD_LINE" -> List.of(
                    "대표님 말씀도 이해합니다만, 내부 예산상 딱 거기가 걸리네요… 정말 죄송하지만 월세 " + finalRate + "%로 한 번만 더 부탁드립니다. 여기가 진짜 마지노선입니다.",
                    "한 발 양보해 주신 건 감사한데 본사 결재선이 딱 월세 " + finalRate + "%까지입니다. 이 조건으로 한 번만 더 검토해 주실 수 있을까요?",
                    "솔직히 말씀드리면 월세 " + finalRate + "%에서 1%라도 넘어가면 품의가 바로 반려됩니다. 마지막으로 " + finalRate + "% · " + finalTerm + "개월 부탁드립니다!"
            );
            case "REDLINE_COMPROMISE" -> List.of(
                    "솔직하게 패를 다 까겠습니다. 본사 예산 한도상 월세 " + finalRate + "% · " + finalTerm + "개월이 저희 최종 마지노선입니다. 여기서 더 올라가면 계약이 어렵습니다.",
                    "월세 " + reqRate + "%는 정말 무리입니다. 저희가 영혼까지 끌어모아 맞출 수 있는 마지막 선이 월세 " + finalRate + "% · " + finalTerm + "개월입니다. 이 이상은 불가합니다.",
                    "더 밀당할 여력이 없네요. 월세 " + finalRate + "% · " + finalTerm + "개월을 마지노선으로 제안드립니다. 괜찮으시면 바로 서명하시죠."
            );
            case "ACCEPTED" -> switch (tenantType) {
                case SpecialLease.TYPE_ENTERPRISE -> List.of(
                        "좋습니다. 본사 결재 라인에 바로 올리겠습니다. 월세 " + finalRate + "% · " + finalTerm + "개월로 계약서 수정해 두었습니다.",
                        "대표님 안목이 확실하시네요. 합리적인 선이라 수용하겠습니다. " + finalRate + "% · " + finalTerm + "개월로 확정하시죠.",
                        "입지가 워낙 좋아서 그 정도 조건은 충분히 감수할 만합니다. 월세 " + finalRate + "% · " + finalTerm + "개월로 바로 서명 진행하겠습니다.",
                        "내부 예산 범위 안쪽이네요. 흔쾌히 수락하겠습니다! 수정된 계약서에 서명만 해 주시면 됩니다."
                );
                case SpecialLease.TYPE_CONSULTING -> List.of(
                        "합리적인 제안 감사합니다. 월세 " + finalRate + "% · " + finalTerm + "개월로 파트너 승인 완료했습니다. 바로 서명하시죠.",
                        "깔끔한 협상이네요! 그 조건(" + finalRate + "% · " + finalTerm + "개월)으로 확정했습니다.",
                        "프로젝트 일정이 급해서 빠르게 합의해 주셔서 감사합니다. 수정된 계약서 확인 후 서명 부탁드립니다.",
                        "좋습니다, 제시하신 조건대로 맞추겠습니다. 바로 도장 찍고 시작하시죠."
                );
                default -> List.of(
                        "오, 그 정도면 쿨하게 받겠습니다! 월세 " + finalRate + "% · " + finalTerm + "개월로 바로 계약서 고쳤어요!",
                        "대표님 협상 실력이 대단하시네요 ㅎㅎ 좋습니다, " + finalRate + "% · " + finalTerm + "개월로 콜입니다!",
                        "공간이 너무 마음에 들어서 그 조건 수락할게요. 바로 사인해 주시면 내일부터 입주 준비하겠습니다!",
                        "예산 살짝 빠듯하지만 여기만한 데가 없네요. " + finalRate + "% · " + finalTerm + "개월로 확정합시다!"
                );
            };
            case "CONCESSION_ACCEPTED" -> List.of(
                    "오, 한 발 양보해 주셨네요! 아까는 솔직히 좀 당황했는데 월세 " + finalRate + "% · " + finalTerm + "개월이라면 흔쾌히 수락하겠습니다.",
                    "대표님께서 현실적인 선으로 내려와 주셔서 마음이 놓입니다. 월세 " + finalRate + "% · " + finalTerm + "개월로 바로 계약서 정리하겠습니다!",
                    "그렇게 조율해 주시니 대화할 맛이 나네요. 아까 불쾌했던 기분은 접고 월세 " + finalRate + "% · " + finalTerm + "개월로 합의하시죠!",
                    "좋습니다, 서로 양보한 깔끔한 조건이네요. 월세 " + finalRate + "% · " + finalTerm + "개월로 확정합니다."
            );
            case "CONCESSION_COMPROMISE" -> List.of(
                    "조금 양보해 주신 성의는 감사합니다. 아까보단 분위기가 훨씬 낫네요. 월세 " + finalRate + "% · " + finalTerm + "개월로 한 번만 더 맞춰보실까요?",
                    "한 발 물러서 주셔서 저도 다시 계산기를 두드려 봤습니다. 월세 " + finalRate + "% · " + finalTerm + "개월 선이면 합의할 수 있겠습니다.",
                    "아까 제안엔 솔직히 놀랐는데, 이 정도면 다시 얘기해 볼 만하네요. 중간선인 월세 " + finalRate + "% · " + finalTerm + "개월 어떠십니까?",
                    "마음이 한결 누그러졌습니다. 월세 " + finalRate + "% · " + finalTerm + "개월까지 맞춰주시면 오늘 바로 사인하겠습니다."
            );
            case "COMPROMISE" -> {
                if (highBaseRent && rng.nextInt(100) < 65) {
                    yield List.of(
                            "이미 기본 월세가 시세보다 +" + buildingRentAdj + "%나 높게 설정되어 있는데 " + reqRate + "%는 너무 과합니다. 월세 " + finalRate + "% · " + finalTerm + "개월로 절충하시죠.",
                            "기본 월세 자체가 주변보다 높은 매물이라 저희도 꽤 부담하고 들어오는 겁니다. 월세 " + finalRate + "% · " + finalTerm + "개월이 한계입니다.",
                            "월세가 원래 높게 잡혀 있는 데다 " + reqRate + "%까지 올리면 본사 승인이 절대 안 납니다. 중간선인 " + finalRate + "% · " + finalTerm + "개월로 맞춰주세요.",
                            "시세보다 +" + buildingRentAdj + "% 비싼 월세를 기준으로 또 올리시면 곤란합니다. 저희가 드릴 수 있는 최대치는 월세 " + finalRate + "% · " + finalTerm + "개월입니다."
                    );
                }
                yield switch (tenantType) {
                    case SpecialLease.TYPE_ENTERPRISE -> List.of(
                            "월세 " + reqRate + "%는 총무팀 예산 한도를 넘습니다. 대신 중간선인 월세 " + finalRate + "% · " + finalTerm + "개월로 맞춰주시면 오늘 바로 결재 올리겠습니다.",
                            "대표님 입장도 이해합니다만, 그 금액은 본사 품의가 반려됩니다. 월세 " + finalRate + "% · " + finalTerm + "개월 선에서 타협하시죠.",
                            "조금 부담스럽네요… 저희도 한 발 양보해서 월세 " + finalRate + "% · " + finalTerm + "개월까지 올려드리겠습니다. 이 정도면 어떠신가요?",
                            "수리비를 저희가 전액 부담하는 점을 고려해 주세요. 월세 " + finalRate + "% · " + finalTerm + "개월이 저희가 드릴 수 있는 현실적인 절충안입니다."
                    );
                    case SpecialLease.TYPE_CONSULTING -> List.of(
                            "이미 높은 예산으로 들어오는데 " + reqRate + "%는 과합니다. 월세 " + finalRate + "% · " + finalTerm + "개월로 절충하시죠.",
                            "본사 재무팀 가이드라인상 " + reqRate + "%는 어렵습니다. 대신 월세 " + finalRate + "% · " + finalTerm + "개월로 상향 조정해 제안드립니다.",
                            "서로 조금씩 양보하죠. 월세 " + finalRate + "% · " + finalTerm + "개월이라면 지금 즉시 계약서 체결 가능합니다.",
                            "예산 테이블을 다시 맞춰봤습니다. 월세 " + finalRate + "% · " + finalTerm + "개월이 마지노선입니다."
                    );
                    default -> List.of(
                            "으악, 이미 프리미엄을 드리고 있는데 " + reqRate + "%는 투자자들이 뭐라고 해요! 대신 월세 " + finalRate + "% · " + finalTerm + "개월로 딱 맞추면 어떨까요?",
                            "대표님 너무 세게 부르셨어요 ㅠㅠ 저희도 런웨이 계산해야 해서… 월세 " + finalRate + "% · " + finalTerm + "개월로 절충 부탁드려요!",
                            "그 금액은 좀 벅차네요. 중간 지점인 월세 " + finalRate + "% · " + finalTerm + "개월로 합의하시면 바로 진행할게요!",
                            "조금만 봐주세요! 월세 " + finalRate + "% · " + finalTerm + "개월까지가 저희 최대치입니다."
                    );
                };
            }
            case "WARNING" -> highBaseRent
                    ? List.of(
                            "기본 월세가 이미 시세보다 +" + buildingRentAdj + "%나 높은 상태입니다. 여기서 월세 " + reqRate + "%까지 요구하시면 협상을 이어가기 어렵습니다.",
                            "월세가 주변보다 비싸다는 걸 감안하고 왔는데, 거기서 더 올리시니 당황스럽네요. 한 번 더 무리하시면 철수하겠습니다.",
                            "이미 월세가 너무 높게 책정된 건물입니다. 현실적인 선으로 내려주시지 않으면 다른 매물로 넘어가겠습니다.",
                            "시세 대비 월세가 높은 편인데 추가 인상까지 고집하시네요… 마지막으로 한 번만 더 기회를 드리겠습니다."
                    )
                    : List.of(
                            "죄송하지만 월세 " + reqRate + "%는 시세를 감안해도 너무 무리한 요구입니다. 조건을 현실적으로 다시 생각해 주시지 않으면 협상을 접겠습니다.",
                            "표정이 굳어질 수밖에 없는 조건이네요… 저희도 후보 건물이 여기만 있는 게 아닙니다. 한 번 더 무리하시면 철수하겠습니다.",
                            "임대인으로서 욕심이 조금 과하신 것 같습니다. 기존 조건에서 크게 벗어나지 않는 선으로 다시 제안해 주세요.",
                            "이건 협상이 아니라 일방적인 통보처럼 느껴지네요. 마지막으로 한 번 더 기회를 드리겠습니다."
                    );
            case "IMMEDIATE_WALKOUT" -> highBaseRent
                    ? List.of(
                            "기본 월세도 시세보다 +" + buildingRentAdj + "%나 높게 걸어두시고 거기서 " + reqRate + "%를 부르시나요? 진짜 양심이 없으시네요! 업계에 그대로 전하겠습니다.",
                            "이미 시세보다 훨씬 비싼 건물인데 여기서 추가 인상까지 요구하시네요. 양심이라는 게 있으신가요? 시간 낭비했습니다, 바로 철수합니다.",
                            "기본 월세가 +" + buildingRentAdj + "%나 높은데 " + reqRate + "%라니… 저희를 호구로 보시는군요. 주변 중개사들에게 이 건물주 성향 분명히 공유하겠습니다.",
                            "원래 월세부터 너무 높아서 참고 왔는데 상식 밖의 배짱 장사네요. 더 들을 필요도 없이 자리에서 일어나겠습니다."
                    )
                    : List.of(
                            "월세 " + reqRate + "%라니… 저희를 호구로 보시는 겁니까? 더 이상 대화할 필요가 없겠네요. 주변 중개사들에게도 이 건물주 성향은 분명히 전해두겠습니다.",
                            "터무니없는 금액을 부르시네요. 시간 낭비했습니다. 계약은 없던 일로 하고, 업계에 주의하라고 공유하겠습니다.",
                            "상식 밖의 요구라 바로 자리에서 일어나겠습니다. 건물주 분이 지나치게 까다롭다는 얘기가 돌 수밖에 없겠군요.",
                            "이 정도 배짱 장사면 저희는 절대 계약 못 합니다. 당장 철수하겠습니다."
                    );
            case "POLITE_WALKOUT" -> highBaseRent
                    ? List.of(
                            "기본 월세가 시세보다 높다 보니 저희 예산과 끝내 간극이 남네요. 좋은 건물 잘 봤습니다, 다음에 기회가 되면 뵙겠습니다.",
                            "월세 부담을 끝까지 검토해 봤지만 내부 기준을 맞추기 어렵습니다. 정중히 철수하겠습니다.",
                            "성실하게 협의해 주셔서 감사합니다. 다만 월세 수준이 저희 예산보다 높아 아쉽게도 다음을 기약하겠습니다."
                    )
                    : List.of(
                            "아쉽지만 저희 예산과 대표님 기대치가 조금 다르네요. 좋은 건물 잘 봤습니다, 다음에 또 기회 되면 뵙겠습니다.",
                            "끝까지 성실하게 협의해 주셔서 감사합니다. 이번엔 조건이 맞지 않아 아쉽게도 다음 기회를 기약하겠습니다.",
                            "서로 최선의 조건을 맞춰봤지만 간극이 남네요. 정중히 철수하겠습니다. 번창하시길 바랍니다!"
                    );
            default -> highBaseRent
                    ? List.of(
                            "기본 월세도 비싼데 계속 무리한 조건만 고집하시니 더 진행할 수 없습니다. 불쾌한 협상이었네요.",
                            "월세가 너무 높은 데다 타협 여지도 없으시군요. 이번 제안은 철회하고 다른 건물을 알아보겠습니다.",
                            "이미 비싼 월세를 더 올리려고만 하시니 소통이 불가능하네요. 좋은 인상은 전혀 남지 않았습니다."
                    )
                    : List.of(
                            "결국 합의점을 찾지 못했네요. 불쾌한 협상이었습니다. 다른 건물로 계약하러 가겠습니다.",
                            "계속 무리한 조건만 고집하시니 더 진행하기 어렵습니다. 협상은 여기서 종료하겠습니다.",
                            "임대인 분과 소통이 너무 힘드네요. 제안은 철회하겠습니다. 좋은 인상은 남지 않았습니다.",
                            "인내심에도 한계가 있습니다. 이번 계약은 백지화하고 다른 매물을 알아보겠습니다."
                    );
        };
        return pool.get(rng.nextInt(pool.size()));
    }

    private String pickMockedDeclineDialogue(String tenantType, int agreedRate, int agreedTerm) {
        var rng = ThreadLocalRandom.current();
        List<String> pool = switch (tenantType) {
            case SpecialLease.TYPE_ENTERPRISE -> List.of(
                    "방금 월세 " + agreedRate + "% · " + agreedTerm + "개월로 합의해 놓고 이제 와서 거절하신다고요? 저희 태성그룹을 농락하시는 겁니까? 임원진과 거래처 중개망에 이 사실을 분명히 알리겠습니다.",
                    "본사 결재까지 올릴 준비를 마쳤는데 다 합의된 계약을 뒤엎으시네요. 이런 식으로 사람 가지고 노는 임대인은 처음 봅니다. 업계 평판 각오하셔야 할 겁니다.",
                    "원하시는 조건 다 맞춰드렸더니 이제 와서 없던 일로 하자니요… 완전히 기만당한 기분입니다. 두 번 다시 거래할 일 없을 겁니다.",
                    "협상을 장난으로 생각하시는 모양이네요. 시간과 신뢰를 바닥에 내던지셨습니다. 주변 법인 총무팀에도 주의하라고 전해두겠습니다."
            );
            case SpecialLease.TYPE_CONSULTING -> List.of(
                    "파트너 승인까지 받아서 선금 송금 준비를 끝냈는데 이제 와서 거절이라니요? 저희를 완전히 농락하셨군요. 업계 네트워크에 이 무책임한 태도를 공유하겠습니다.",
                    "월세 " + agreedRate + "% · " + agreedTerm + "개월 조건을 본인 입으로 요구해서 합의해 놓고 파기하시네요. 프로답지 못한 최악의 임대인입니다.",
                    "이럴 거면 대체 왜 협상 테이블에 앉으신 겁니까? 시간 낭비에 모욕감까지 주시네요. 다시는 이 건물 근처도 오지 않겠습니다.",
                    "글로벌 프로젝트 일정까지 맞춰놨는데 합의 직후 일방 파기라니 기가 막히네요. 신뢰를 완전히 잃으셨습니다."
            );
            default -> List.of(
                    "아니 대표님, 방금 " + agreedRate + "% · " + agreedTerm + "개월로 콜해 놓고 갑자기 거절하시면 저희를 놀리신 건가요?! 스타트업 커뮤니티에 다 올라갈 겁니다!",
                    "원하시는 대로 다 맞춰드렸는데 서명 직전에 엎으시다니… 진짜 농락당한 기분이네요. 다른 팀들한테도 여기 절대 계약하지 말라고 할 겁니다.",
                    "장난치시는 건가요? 저희 내일 입주 준비까지 시작하려 했는데 합의해 놓고 거절이라니 너무 무례하시네요!",
                    "시간 다 빼앗고 합의까지 끝내놓고 뒤통수를 치시네요… 임대인 신뢰도가 바닥이라는 소문이 금방 돌 겁니다."
            );
        };
        return pool.get(rng.nextInt(pool.size()));
    }

    private Optional<OwnedBuilding> ownedBuilding(Player player, long buildingId) {
        return buildings.findById(buildingId).filter(b -> player.getId().equals(b.getPlayer().getId()));
    }

    private boolean eligible(Player player, OwnedBuilding building) {
        return !building.isOccupied() && !building.isSpecializedBusiness()
                && !building.isDepositMode() && building.getHeldDepositAmount() == 0
                && !building.isProtectedTenant() && !building.isSecretaryResident() && cityUnlocked(player, building.getCity())
                && !secretaries.reservedForSecretary(player, building);
    }

    private boolean cityUnlocked(Player player, String city) {
        return reputation.isCityAccessible(player, city);
    }

    private void record(Player player, OwnedBuilding building, RecordType type, String title, String memo) {
        records.save(new MonthlyRecord(player, type, title, null, 0, building.getName(), memo));
    }

    public record SecretaryHint(boolean present, String name, String imagePath, int bonusPercent, String advice) {}

    public record Offer(
            long buildingId,
            String buildingName,
            String city,
            String tenantName,
            SpecialLease terms,
            String deadline,
            String firstPaymentDate,
            String greeting,
            SecretaryHint secretaryHint,
            String landlordName
    ) {}

    public record NegotiationReply(
            String status,
            boolean walkedOut,
            String message,
            int currentRentRate,
            long currentMonthlyRent,
            int currentTermMonths,
            int remainingRounds,
            int moodLevel,
            String moodLabel,
            int reputationLost,
            boolean redLineDeclared,
            String systemNote
    ) {
        static NegotiationReply error(String note) {
            return new NegotiationReply("ERROR", false, note, 0, 0L, 0, 0, 0, "", 0, false, note);
        }
    }

    public record AcceptReply(
            boolean ok,
            String error,
            String buildingName,
            String tenantName,
            int rentRate,
            long monthlyRent,
            int termMonths,
            int reputationBonus,
            int upfrontMonths,
            long upfrontNetAmount
    ) {
        static AcceptReply error(String msg) {
            return new AcceptReply(false, msg, "", "", 0, 0L, 0, 0, 0, 0L);
        }
    }

    public record DeclineReply(
            boolean ok,
            String error,
            boolean mocked,
            String message,
            int reputationLost,
            String systemNote
    ) {
        static DeclineReply error(String msg) {
            return new DeclineReply(false, msg, false, "", 0, msg);
        }
    }
}
