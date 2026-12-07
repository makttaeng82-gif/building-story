package com.game.buildingstory.web;

import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.SecretaryCatalog;
import com.game.buildingstory.service.SecretaryProfileService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Controller
@RequestMapping("/character-settings")
public class CharacterSettingsController {
    private static final long MAX_FILE_BYTES = 4L * 1024 * 1024;
    private final SecretaryCatalog catalog;
    private final SecretaryProfileService profiles;
    private final PlayerRepository players;

    public CharacterSettingsController(SecretaryCatalog catalog, SecretaryProfileService profiles, PlayerRepository players) {
        this.catalog = catalog;
        this.profiles = profiles;
        this.players = players;
    }

    @GetMapping
    public String show(@RequestParam(defaultValue = "") String from, @RequestParam(defaultValue = "false") boolean edit,
                       HttpSession session, Model model) {
        var player = players.findById(playerId(session)).orElse(null);
        if (player == null) {
            return "redirect:/login";
        }
        boolean first = !player.isSecretaryProfilesConfigured();
        model.addAttribute("characters", profiles.presentations(player.getId()));
        model.addAttribute("firstSetup", first);
        model.addAttribute("chooseMode", first && !edit);
        model.addAttribute("from", from);
        model.addAttribute("returnUrl", destination(from));
        return "character-settings";
    }

    @PostMapping("/automatic")
    public String automatic(HttpSession session) {
        long id = playerId(session);
        if (!players.existsById(id)) {
            return "redirect:/login";
        }
        profiles.configure(id, List.of());
        return "redirect:/";
    }

    @PostMapping("/save")
    public String save(@RequestParam(defaultValue = "") String from, MultipartHttpServletRequest request,
                       HttpSession session, RedirectAttributes redirect) {
        long id = playerId(session);
        if (!players.existsById(id)) {
            return "redirect:/login";
        }
        try {
            List<SecretaryProfileService.Change> changes = new ArrayList<>();
            for (var spec : catalog.all()) {
                String key = spec.key();
                changes.add(new SecretaryProfileService.Change(key, field(request, "name-" + key),
                        field(request, "occupation-" + key), portraitBytes(request.getFile("portrait-" + key)),
                        request.getParameter("remove-" + key) != null));
            }
            profiles.configure(id, changes);
            return "redirect:" + destination(from);
        } catch (IllegalArgumentException | IOException exception) {
            redirect.addFlashAttribute("error", exception instanceof IllegalArgumentException
                    ? exception.getMessage() : "이미지를 읽을 수 없습니다.");
            redirect.addAttribute("edit", true);
            redirect.addAttribute("from", from);
            return "redirect:/character-settings";
        }
    }

    @GetMapping("/portrait/{key}")
    public ResponseEntity<byte[]> portrait(@PathVariable String key, HttpSession session) {
        return profiles.portrait(playerId(session), key)
                .map(bytes -> ResponseEntity.ok().cacheControl(CacheControl.noStore())
                        .contentType(MediaType.IMAGE_PNG).header("X-Content-Type-Options", "nosniff").body(bytes))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    private byte[] portraitBytes(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            return null;
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new IllegalArgumentException("사진 한 장은 4MB 이하여야 합니다.");
        }
        try (var input = file.getInputStream();
             var imageStream = new javax.imageio.stream.MemoryCacheImageInputStream(input)) {
            var readers = ImageIO.getImageReaders(imageStream);
            if (!readers.hasNext()) {
                throw new IllegalArgumentException("PNG 또는 JPEG 사진을 선택하세요.");
            }
            var reader = readers.next();
            try {
                if (!Set.of("png", "jpeg").contains(reader.getFormatName().toLowerCase(java.util.Locale.ROOT))) {
                    throw new IllegalArgumentException("PNG 또는 JPEG 사진을 선택하세요.");
                }
                reader.setInput(imageStream, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width > 4096 || height > 4096) {
                    throw new IllegalArgumentException("사진 가로·세로는 각각 4096픽셀 이하여야 합니다.");
                }
                var parameters = reader.getDefaultReadParam();
                int step = Math.max(1, (Math.max(width, height) + 767) / 768);
                parameters.setSourceSubsampling(step, step, 0, 0);
                var output = new ByteArrayOutputStream();
                ImageIO.write(reader.read(0, parameters), "png", output);
                return output.toByteArray();
            } finally {
                reader.dispose();
            }
        }
    }

    private static String field(MultipartHttpServletRequest request, String name) {
        String value = request.getParameter(name);
        return value == null ? "" : value.strip();
    }

    private static long playerId(HttpSession session) {
        return session.getAttribute(SessionKeys.PLAYER_ID) instanceof Long id ? id : -1L;
    }

    private static String destination(String from) {
        return switch (from) {
            case "city", "stocks", "company" -> "/main?view=" + from;
            case "info" -> "/info";
            default -> "/";
        };
    }
}
