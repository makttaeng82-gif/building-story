# Current Handoff

## 최신 인수인계

- 먼저 [전체 작업 인수인계](docs/GAMEPLAY_AND_UI_HANDOFF.md)를 읽는다. 아래 영문 내용은 이전 스냅샷이다.
- 2026-12-07 점검 기준 브랜치는 `codex/economy-rebalance`, 로컬 `/login` 응답은 HTTP 200이다. 작업 트리에 미커밋 변경이 있으므로 원격과 같다고 가정하지 않는다.
- 서버 상태, 주식 수수료, 로컬판 저장·실행 방식 등은 아래 스냅샷보다 현재 코드와 최신 문서를 우선한다.

## Project

- Path: `D:\codex\gameproject`
- App: Spring Boot building management game
- Server URL: `http://localhost:8080`
- Run: `.\gradlew.bat bootRun`
- Test: `.\gradlew.bat test --console=plain`
- Account rule: username 2-20 chars, password at least 4 chars.
- Start new work by reading this file first.
- Read/write Markdown handoff files as UTF-8.
- Do not use `handoff-summary.txt` by default; it is large and partially mojibake.

## Current State

- Current branch: `codex/economy-rebalance`
- Remote: `origin/codex/economy-rebalance`
- Latest pushed work includes economy balance v3, city market indexes, and the won-based securities account.
- Server is stopped. Port 8080 has no listener.
- Last verification before push: `.\gradlew.bat test --console=plain` passed.

## Shared Daily Time Flow

- `GameService.processTick()` is the only place that calls `player.advanceDay()`.
- Date-dependent content is executed by `DailyGameOrchestrator`.
- Processor order is fixed as settlement, auction gate, stock, then city events.
- New content that shares game time should implement `DailyGameProcessor`; it must not advance the date itself.
- `DailyProcessResult` separates combinable notices from terminal `EVENT:` and `AUCTION:` signals.

## Recent Stock Work

- Stock content unlocks after Seoul unlock schedule.
- Stock screen exists as `/main?view=stocks`.
- Stock screen shares main game time flow.
- Stock screen sends `/tick?view=stocks`.
- City event/auction reload signals are deferred while viewing stocks.
- City events can be created in background and shown after returning to city view.
- Stock market initializes 15 companies:
  - IT 3, food 3, retail 3, manufacturing 3, telecom 3.
  - Each industry has one safe, one normal, one aggressive stock internally.
  - Safe/normal/aggressive labels are not shown in the stock list.
- Stock prices update every 5 elapsed days.
- Stock chart is server-rendered SVG candlestick.
- Stock prices and the securities account use won.
- Buy/sell fee: 0.5%, rounded up.
- Buy/sell are immediate market-price actions.
- Loss is limited to principal; no margin/debt stock trading.
- Stock trade history exists.
- Trade history currently shows records from the last 90 days.
- Trade history filters:
  - all
  - buy
  - sell
  - by stock
- Securities deposit/withdrawal has quick buttons:
  - all available
  - 100k
  - 1m
  - 10m coin
- Stock right-side panel shows holding summary above recent city records.
- Holding summary shows:
  - held stock count
  - total shares
  - total cost
  - total valuation
  - profit/loss

## Stock Events

- Stock industry boom/recession events are implemented.
- Occur only after stock content is unlocked.
- Monthly chance: 15%.
- Random industry: IT, food, retail, manufacturing, telecom.
- Random trend: boom or recession.
- Duration: next 2 stock price updates.
- Boom effect: random +3% to +8% industry effect per affected stock update.
- Recession effect: random -3% to -8% industry effect per affected stock update.
- Event modal images are stored under `src/main/resources/static/assets/stock-news/`.
- Stock industry news records use `RecordType.STOCK_EVENT`.

## Real Estate News Events

- City real-estate boom/fall news events exist.
- Applies to current city only.
- Monthly chance: 15%.
- Effect duration: next 2 market refreshes.
- Real-estate news images are under `src/main/resources/static/assets/news/`.

## Important Files

- Stock service: `src/main/java/com/game/buildingstory/service/StockService.java`
- Stock entities:
  - `src/main/java/com/game/buildingstory/domain/OwnedStock.java`
  - `src/main/java/com/game/buildingstory/domain/StockPriceHistory.java`
  - `src/main/java/com/game/buildingstory/domain/StockTradeHistory.java`
- Stock view fragment: `src/main/resources/templates/fragments/main-stock-panel.html`
- Main view: `src/main/resources/templates/main.html`
- Frontend logic: `src/main/resources/static/app.js`
- Styles: `src/main/resources/static/styles.css`
- Controller: `src/main/java/com/game/buildingstory/web/GameController.java`
- Model assembler: `src/main/java/com/game/buildingstory/web/MainPageModelAssembler.java`
- Tests: `src/test/java/com/game/buildingstory/BuildingStoryApplicationTests.java`
- Daily time processors: `src/main/java/com/game/buildingstory/service/time/`
- Daily orchestrator tests: `src/test/java/com/game/buildingstory/service/time/DailyGameOrchestratorTests.java`

## Validation Notes

- Regression tests cover:
  - stock unlock after Seoul schedule
  - 5-day stock price updates
  - stock coin exchange and immediate buy/sell with fee
  - stock-view deferred city events
  - stock industry news activation and 2-update duration
  - real-estate news 2-refresh duration
- Last full test run passed 65 tests.

## Economy Simulation

- Run with `./gradlew economySimulation`.
- Uses fixed seed `20260718` and 10,000 runs per strategy.
- Generated report: `build/reports/economy-simulation.md`.
- Reviewed report: `docs/content-design/ECONOMY_SIMULATION_REPORT.md`.
- Current result: all strategies progress slower than the target ranges and do not unlock stocks within 240 months.
- Secretary 1 base salary was reduced from 2,000,000 won to 500,000 won after cash-flow comparison.
- Secretary 2 maximum salary remains an observation item; secretaries 3-6 remain unchanged.

## Known Tooling Notes

- `gh` command is unavailable.
- Use normal `git` for commit/push.
- If PR creation is needed, install/configure GitHub CLI or create PR manually on GitHub.

## Suggested Next Work

- Adjust Cheongju and Sejong capital formation so the loan-growth strategy reaches Sejong in 12-30 months.
- Rebalance repeat rental-management reputation and first-purchase milestone reputation.
- Reduce the active trading strategy's trading-income share from 56.2% to at most 50%.
- Re-run the same simulation seed before changing stock or company unlock conditions.
