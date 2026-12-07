package com.game.buildingstory.web;

import com.game.buildingstory.desktop.LocalGameUpdater;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
public class LocalUpdateController {

    @GetMapping("/local-updates/status")
    public Map<String, Object> updateStatus(@RequestParam(defaultValue = "false") boolean force) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("currentVersion", LocalGameUpdater.currentVersion());
        body.put("updating", LocalGameUpdater.isUpdating());
        var latestOpt = LocalGameUpdater.latestReleaseInfo(force);
        var updateOpt = LocalGameUpdater.cachedLatestRelease();
        if (latestOpt.isEmpty()) {
            body.put("available", false);
            return body;
        }
        var latest = latestOpt.get();
        body.put("available", updateOpt.isPresent());
        body.put("latestTag", latest.tagName());
        body.put("latestVersion", latest.version());
        body.put("title", latest.title());
        body.put("notes", latest.releaseNotes());
        body.put("releaseUrl", latest.releaseUrl());
        body.put("supportsAutoUpdate", updateOpt.map(LocalGameUpdater.UpdateInfo::supportsAutoUpdate).orElse(false));
        return body;
    }

    @PostMapping("/local-updates/apply")
    public Map<String, Object> applyUpdate() {
        boolean started = LocalGameUpdater.triggerInGameAutoUpdate();
        return Map.of(
                "started", started,
                "message", started
                        ? "업데이트를 다운로드하고 적용 중입니다. 잠시 후 새 버전으로 자동 재시작됩니다."
                        : "현재 환경에서는 자동 업데이트를 실행할 수 없습니다. 릴리즈 페이지에서 직접 다운로드해 주세요."
        );
    }
}
