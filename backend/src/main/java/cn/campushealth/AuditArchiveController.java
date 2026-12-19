package cn.campushealth;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/audit-archives")
class AuditArchiveController {
    private final AuditArchiveService archives;

    AuditArchiveController(AuditArchiveService archives) {
        this.archives = archives;
    }

    @GetMapping
    Object list(@RequestAttribute Actor actor, @RequestParam String date) {
        return archives.list(actor, date);
    }

    @PostMapping
    Object create(@RequestAttribute Actor actor, @RequestParam String date) {
        return archives.create(actor, date);
    }

    @GetMapping("/{date}/{file}")
    ResponseEntity<byte[]> download(@RequestAttribute Actor actor, @PathVariable String date, @PathVariable String file) {
        byte[] data = archives.read(actor, date, file);
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_TYPE, "text/csv; charset=UTF-8")
                .header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=\"audit-" + date + "-" + file + ".csv\"")
                .body(data);
    }
}
