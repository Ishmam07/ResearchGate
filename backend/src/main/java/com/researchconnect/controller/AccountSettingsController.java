package com.researchconnect.controller;

import com.researchconnect.security.ResearchConnectUserDetails;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Every query is scoped to the signed-in user; no user id is accepted from the client. */
@RestController
@RequestMapping("/api/v1/account")
public class AccountSettingsController {
    private static final String URL = "^$|^https?://\\S+$";
    private final JdbcTemplate jdbc;

    public AccountSettingsController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public record Settings(
            @NotNull @Size(max = 150000) @Pattern(regexp = "^$|^data:image/jpeg;base64,[A-Za-z0-9+/=]+$") String photo,
            @NotNull @Size(max = 30) String phone,
            @NotNull @Size(max = 300) @Pattern(regexp = URL) String github,
            @NotNull @Size(max = 300) @Pattern(regexp = URL) String linkedin,
            @NotNull @Size(max = 300) @Pattern(regexp = URL) String portfolio,
            @NotNull @Size(max = 1000) String skills,
            @Min(0) @Max(16) int palette,
            @NotNull @Pattern(regexp = "dark|light") String theme,
            @NotNull @Pattern(regexp = "en|bn") String lang,
            boolean compact, boolean sidebar) {}

    public record Issue(@NotBlank @Size(max = 2000) String message) {}

    @GetMapping("/settings")
    public Map<String, Object> get(@AuthenticationPrincipal ResearchConnectUserDetails principal) {
        var rows = jdbc.query("SELECT * FROM account_settings WHERE user_id = ?", (r, i) -> new Settings(
                text(r.getString("photo")), text(r.getString("phone")), text(r.getString("github")),
                text(r.getString("linkedin")), text(r.getString("portfolio")), text(r.getString("skills")),
                r.getInt("palette"), r.getString("theme"), r.getString("lang"),
                r.getBoolean("compact"), r.getBoolean("sidebar")), principal.getUserId());
        return rows.isEmpty() ? Map.of("saved", false) : Map.of("saved", true, "settings", rows.get(0));
    }

    @PutMapping("/settings")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void put(@AuthenticationPrincipal ResearchConnectUserDetails principal, @Valid @RequestBody Settings s) {
        jdbc.update("""
                INSERT INTO account_settings (user_id, photo, phone, github, linkedin, portfolio, skills, palette, theme, lang, compact, sidebar)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?)
                ON CONFLICT (user_id) DO UPDATE SET photo=EXCLUDED.photo, phone=EXCLUDED.phone, github=EXCLUDED.github,
                linkedin=EXCLUDED.linkedin, portfolio=EXCLUDED.portfolio, skills=EXCLUDED.skills, palette=EXCLUDED.palette,
                theme=EXCLUDED.theme, lang=EXCLUDED.lang, compact=EXCLUDED.compact, sidebar=EXCLUDED.sidebar, updated_at=now()
                """, principal.getUserId(), s.photo(), s.phone(), s.github(), s.linkedin(), s.portfolio(), s.skills(),
                s.palette(), s.theme(), s.lang(), s.compact(), s.sidebar());
    }

    @PostMapping("/issues")
    @ResponseStatus(HttpStatus.CREATED)
    public void report(@AuthenticationPrincipal ResearchConnectUserDetails principal, @Valid @RequestBody Issue issue) {
        jdbc.update("INSERT INTO issue_reports (user_id, message) VALUES (?, ?)", principal.getUserId(), issue.message().trim());
    }

    private static String text(String value) { return value == null ? "" : value; }
}
