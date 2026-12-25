package com.game.buildingstory.service;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.web.MoneyText;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Random;

/**
 * 재직 중 직장 업무(O/X 서류 판정)와 직장 월급·퇴직금 단일 계산 서비스.
 *
 * - 6건 = 100%(300만원), 9건 = 150%(450만원), 건당 50만원, 최소 25%(75만원).
 * - 기존 저장본처럼 월간 완료 건수가 null이면 해당 월만 300만원을 지급하고 다음 달부터 새 규칙을 적용한다.
 * - 카드는 (플레이어 ID, 연월, 카드 번호)로 결정적으로 생성하므로 서버가 정답과 중복 제출을 검증할 수 있다.
 */
@Service
public class JobWorkService {
    public static final long BASE_MONTHLY_SALARY = 3_000_000L;
    public static final long SALARY_PER_TASK = 500_000L;
    public static final long MIN_MONTHLY_SALARY = 750_000L;
    public static final long MAX_MONTHLY_SALARY = 4_500_000L;
    public static final int QUOTA_TASKS = 6;
    public static final int MAX_TASKS = 9;
    public static final long SEVERANCE_PER_DAY = 300_000L;

    private static final String[] EXPENSE_ITEMS = {
            "팀 회식비", "사무용품 구입", "외근 택시비", "거래처 다과비", "프린터 토너", "야근 식대"
    };
    private static final String[] TRAVEL_ITEMS = {
            "대전 고객사 출장", "부산 현장 점검", "인천 협력사 미팅", "세종 관공서 방문", "서울 세미나 참석"
    };
    private static final String[] CONTRACT_ITEMS = {
            "임대차 갱신서", "유지보수 계약서", "물품 납품서", "보안 서약서", "용역 계약서"
    };
    private static final String[] CARD_ITEMS = {
            "점심 업무 식대", "주차 정산", "문구류 결제", "회의 다과", "택배 발송비", "도서 구입비"
    };

    private final PlayerRepository playerRepository;
    private final MoneyText moneyText;

    public JobWorkService(PlayerRepository playerRepository, MoneyText moneyText) {
        this.playerRepository = playerRepository;
        this.moneyText = moneyText;
    }

    /** 재직 중 예상 월급을 계산한다. 퇴사했으면 0원, 옛 저장본(null)은 그 달만 300만원이다. */
    public static long expectedMonthlySalary(Player player) {
        if (player == null || !player.isEmployed()) {
            return 0L;
        }
        Integer rawCompleted = player.getMonthlyJobTasksCompletedRaw();
        if (rawCompleted == null) {
            return BASE_MONTHLY_SALARY;
        }
        return salaryForCompletedTasks(rawCompleted);
    }

    /** 완료 건수에 따른 월급: max(25%, min(150%, 달성률)) = max(75만원, min(450만원, 건수 × 50만원)). */
    public static long salaryForCompletedTasks(int completedTasks) {
        int clamped = Math.max(0, Math.min(MAX_TASKS, completedTasks));
        long proportional = clamped * SALARY_PER_TASK;
        return Math.max(MIN_MONTHLY_SALARY, Math.min(MAX_MONTHLY_SALARY, proportional));
    }

    /** 퇴직금 = 경과일 × 30만원. */
    public static long severanceAmount(Player player) {
        return Math.max(0, player.getElapsedDays()) * SEVERANCE_PER_DAY;
    }

    /** 상단 직장 카드에 띄울 짧은 요약. */
    public SummaryView summary(Player player) {
        if (player == null || !player.isEmployed()) {
            return new SummaryView(false, 0, QUOTA_TASKS, MAX_TASKS, 0L, "0원", "", false, false, false);
        }
        boolean legacyGrace = player.getMonthlyJobTasksCompletedRaw() == null;
        int completed = player.getMonthlyJobTasksCompleted();
        long expectedSalary = expectedMonthlySalary(player);
        String salaryText = compactManwon(expectedSalary);
        boolean done = completed >= MAX_TASKS;
        boolean firstMonthHint = !legacyGrace && player.getYear() == 1 && player.getMonth() == 1
                && completed == 0 && player.getMonthlyJobCardIndex() == 0;
        String statusLine = legacyGrace
                ? "예상 월급 " + salaryText
                : progressText(completed) + " · 예상 월급 " + salaryText;
        return new SummaryView(
                true, completed, QUOTA_TASKS, MAX_TASKS, expectedSalary, salaryText,
                statusLine, done, legacyGrace, firstMonthHint
        );
    }

    @Transactional(readOnly = true)
    public StateView currentState(long playerId) {
        Player player = playerRepository.findById(playerId).orElseThrow();
        if (!player.isEmployed()) {
            throw new IllegalStateException("퇴사 후에는 직장 업무를 진행할 수 없습니다.");
        }
        return buildState(player);
    }

    @Transactional
    public SubmitResult submit(long playerId, int monthIndex, int cardIndex, boolean approve) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        if (!player.isEmployed()) {
            throw new IllegalStateException("퇴사 후에는 직장 업무를 진행할 수 없습니다.");
        }
        int completed = player.getMonthlyJobTasksCompleted();
        if (completed >= MAX_TASKS) {
            return new SubmitResult("ALREADY_DONE", false, approve, "이번 달 업무를 모두 마쳤습니다.", buildState(player));
        }
        int expectedIndex = player.getMonthlyJobCardIndex();
        // 시간이 흐르는 채로 처리하므로 달이 바뀌는 사이에 낸 지난달 서류도 걸러 낸다.
        if (monthIndex != monthIndex(player)) {
            return new SubmitResult("DUPLICATE", false, approve, "달이 바뀌었습니다. 이번 달 기준으로 다시 봐 주세요.", buildState(player));
        }
        if (cardIndex != expectedIndex) {
            return new SubmitResult("DUPLICATE", false, approve, "이미 처리한 서류입니다.", buildState(player));
        }

        GeneratedCard card = generateCard(player.getId(), player.getYear(), player.getMonth(), expectedIndex);
        boolean correct = (card.shouldApprove() == approve);
        // 옛 저장본이 첫 달 도중에 업무를 시작해도 다음 달까지 기다리지 않고 현재 기록으로 전환한다.
        player.advanceMonthlyJobCard(correct, MAX_TASKS);

        String message;
        if (correct) {
            long updatedSalary = expectedMonthlySalary(player);
            if (player.getMonthlyJobTasksCompleted() >= MAX_TASKS) {
                message = "처리 완료 · 이번 달 업무 끝 (예상 월급 " + compactManwon(updatedSalary) + ")";
            } else {
                message = "처리 완료 · 예상 월급 " + compactManwon(updatedSalary);
            }
        } else {
            message = card.reasonText();
        }
        return new SubmitResult(correct ? "CORRECT" : "WRONG", correct, approve, message, buildState(player));
    }

    private StateView buildState(Player player) {
        RuleSpec rule = ruleForMonth(player.getYear(), player.getMonth());
        int completed = player.getMonthlyJobTasksCompleted();
        boolean done = completed >= MAX_TASKS;
        boolean legacyGrace = player.getMonthlyJobTasksCompletedRaw() == null;
        long expectedSalary = expectedMonthlySalary(player);
        String salaryText = compactManwon(expectedSalary);
        String statusLine = legacyGrace
                ? "예상 월급 " + salaryText
                : progressText(completed) + " · 예상 월급 " + salaryText;
        CardView nextCard = null;
        if (!done) {
            int idx = player.getMonthlyJobCardIndex();
            GeneratedCard generated = generateCard(player.getId(), player.getYear(), player.getMonth(), idx);
            nextCard = new CardView(monthIndex(player), idx, generated.docType(), generated.title(), generated.details());
        }
        return new StateView(
                true,
                completed,
                QUOTA_TASKS,
                MAX_TASKS,
                expectedSalary,
                salaryText,
                statusLine,
                rule.title(),
                rule.description(),
                done,
                legacyGrace,
                nextCard
        );
    }

    static int monthIndex(Player player) {
        return player.getYear() * 12 + player.getMonth();
    }

    static RuleSpec ruleForMonth(int year, int month) {
        int slot = Math.floorMod((year - 1) * 12 + (month - 1), 4);
        return switch (slot) {
            case 0 -> new RuleSpec("지출결의서 검수", "10만원 초과 또는 영수증 없음은 반려");
            case 1 -> new RuleSpec("출장비 정산", "사전 결재 없음 또는 30만원 초과는 반려");
            case 2 -> new RuleSpec("계약서 날인 검토", "대표 서명 누락 또는 기간 미기재는 반려");
            default -> new RuleSpec("법인카드 사용 확인", "주말 사용 또는 15만원 초과는 반려");
        };
    }

    /** (플레이어 ID, 연, 월, 카드 번호)로 애매하지 않은 O/X 서류 카드를 결정적으로 만든다. */
    static GeneratedCard generateCard(Long playerId, int year, int month, int cardIndex) {
        long pid = playerId == null ? 0L : playerId;
        long seed = pid * 1_000_003L + ((long) year * 12L + month) * 9_973L + cardIndex * 131L + 17L;
        Random rng = new Random(seed);
        int slot = Math.floorMod((year - 1) * 12 + (month - 1), 4);
        boolean shouldApprove = rng.nextBoolean();

        return switch (slot) {
            case 0 -> {
                String item = EXPENSE_ITEMS[rng.nextInt(EXPENSE_ITEMS.length)];
                int amountMan;
                boolean hasReceipt;
                String reason;
                if (shouldApprove) {
                    amountMan = 2 + rng.nextInt(9); // 2~10만원
                    hasReceipt = true;
                    reason = "10만원 이하이고 영수증이 있어 승인 대상입니다.";
                } else {
                    int failKind = rng.nextInt(3);
                    if (failKind == 0) {
                        amountMan = 12 + rng.nextInt(13); // 12~24만원
                        hasReceipt = true;
                        reason = "10만원 초과라 반려 대상입니다.";
                    } else if (failKind == 1) {
                        amountMan = 2 + rng.nextInt(9);
                        hasReceipt = false;
                        reason = "영수증이 없어 반려 대상입니다.";
                    } else {
                        amountMan = 12 + rng.nextInt(13);
                        hasReceipt = false;
                        reason = "10만원 초과이고 영수증도 없어 반려 대상입니다.";
                    }
                }
                yield new GeneratedCard(
                        "지출결의서",
                        item,
                        List.of(
                                new DetailRow("청구 금액", amountMan + "만원"),
                                new DetailRow("영수증", hasReceipt ? "있음" : "없음")
                        ),
                        shouldApprove,
                        reason
                );
            }
            case 1 -> {
                String item = TRAVEL_ITEMS[rng.nextInt(TRAVEL_ITEMS.length)];
                int amountMan;
                boolean preApproved;
                String reason;
                if (shouldApprove) {
                    amountMan = 8 + rng.nextInt(23); // 8~30만원
                    preApproved = true;
                    reason = "사전 결재가 완료되었고 30만원 이하라 승인 대상입니다.";
                } else {
                    int failKind = rng.nextInt(3);
                    if (failKind == 0) {
                        amountMan = 32 + rng.nextInt(19); // 32~50만원
                        preApproved = true;
                        reason = "30만원 초과라 반려 대상입니다.";
                    } else if (failKind == 1) {
                        amountMan = 8 + rng.nextInt(23);
                        preApproved = false;
                        reason = "사전 결재가 없어 반려 대상입니다.";
                    } else {
                        amountMan = 32 + rng.nextInt(19);
                        preApproved = false;
                        reason = "사전 결재가 없고 30만원 초과라 반려 대상입니다.";
                    }
                }
                yield new GeneratedCard(
                        "출장비 정산서",
                        item,
                        List.of(
                                new DetailRow("정산 금액", amountMan + "만원"),
                                new DetailRow("사전 결재", preApproved ? "완료" : "없음")
                        ),
                        shouldApprove,
                        reason
                );
            }
            case 2 -> {
                String item = CONTRACT_ITEMS[rng.nextInt(CONTRACT_ITEMS.length)];
                boolean hasSignature;
                boolean hasPeriod;
                String reason;
                if (shouldApprove) {
                    hasSignature = true;
                    hasPeriod = true;
                    reason = "대표 서명과 계약 기간이 모두 기재되어 승인 대상입니다.";
                } else {
                    int failKind = rng.nextInt(3);
                    if (failKind == 0) {
                        hasSignature = false;
                        hasPeriod = true;
                        reason = "대표 서명이 누락되어 반려 대상입니다.";
                    } else if (failKind == 1) {
                        hasSignature = true;
                        hasPeriod = false;
                        reason = "계약 기간이 미기재라 반려 대상입니다.";
                    } else {
                        hasSignature = false;
                        hasPeriod = false;
                        reason = "대표 서명과 계약 기간이 모두 빠져 반려 대상입니다.";
                    }
                }
                yield new GeneratedCard(
                        "계약 검토서",
                        item,
                        List.of(
                                new DetailRow("대표 서명", hasSignature ? "기재" : "누락"),
                                new DetailRow("계약 기간", hasPeriod ? "기재" : "미기재")
                        ),
                        shouldApprove,
                        reason
                );
            }
            default -> {
                String item = CARD_ITEMS[rng.nextInt(CARD_ITEMS.length)];
                int amountMan;
                boolean weekday;
                String reason;
                if (shouldApprove) {
                    amountMan = 3 + rng.nextInt(13); // 3~15만원
                    weekday = true;
                    reason = "평일 사용이고 15만원 이하라 승인 대상입니다.";
                } else {
                    int failKind = rng.nextInt(3);
                    if (failKind == 0) {
                        amountMan = 17 + rng.nextInt(14); // 17~30만원
                        weekday = true;
                        reason = "15만원 초과라 반려 대상입니다.";
                    } else if (failKind == 1) {
                        amountMan = 3 + rng.nextInt(13);
                        weekday = false;
                        reason = "주말 사용이라 반려 대상입니다.";
                    } else {
                        amountMan = 17 + rng.nextInt(14);
                        weekday = false;
                        reason = "주말 사용이고 15만원 초과라 반려 대상입니다.";
                    }
                }
                yield new GeneratedCard(
                        "법인카드 내역",
                        item,
                        List.of(
                                new DetailRow("사용 요일", weekday ? "평일" : "주말"),
                                new DetailRow("결제 금액", amountMan + "만원")
                        ),
                        shouldApprove,
                        reason
                );
            }
        };
    }

    /** 기준 6건을 채운 뒤에는 상여 한도인 9건까지 남은 양을 보여 준다. */
    static String progressText(int completed) {
        return completed + "/" + (completed > QUOTA_TASKS ? MAX_TASKS : QUOTA_TASKS) + "건";
    }

    public String compactManwon(long amount) {
        if (amount <= 0) {
            return "0원";
        }
        if (amount % 10_000L == 0L && amount < 100_000_000L) {
            return String.format("%,d만원", amount / 10_000L);
        }
        return moneyText.format(amount);
    }

    public record RuleSpec(String title, String description) {}
    public record DetailRow(String label, String value) {}
    public record GeneratedCard(String docType, String title, List<DetailRow> details, boolean shouldApprove, String reasonText) {}
    public record CardView(int monthIndex, int cardIndex, String docType, String title, List<DetailRow> details) {}
    public record SummaryView(
            boolean employed, int completed, int quota, int maxTasks,
            long expectedSalary, String expectedSalaryText, String statusLine,
            boolean done, boolean legacyGrace, boolean firstMonthHint
    ) {}
    public record StateView(
            boolean employed, int completed, int quota, int maxTasks,
            long expectedSalary, String expectedSalaryText, String statusLine,
            String ruleTitle, String ruleText, boolean done, boolean legacyGrace, CardView card
    ) {}
    public record SubmitResult(String status, boolean correct, boolean stampedApprove, String message, StateView state) {}
}
