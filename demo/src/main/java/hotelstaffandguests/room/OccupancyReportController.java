
package hotelstaffandguests.room;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/reports")
public class OccupancyReportController {

    private final OccupancyReportService occupancyReportService;

    public OccupancyReportController(
            OccupancyReportService occupancyReportService) {

        this.occupancyReportService = occupancyReportService;
    }

    @GetMapping("/occupancy")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPTIONIST')")
    public ResponseEntity<Map<String, Object>> getOccupancy(
            @RequestParam Long hotelId,
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate date) {

        // 1. Apelam serviciul de raportare.
        Map<String, Object> report =
                occupancyReportService.getOccupancy(
                        hotelId,
                        date
                );

        // 2. Returnam raportul.
        return ResponseEntity.ok(report);
    }
}
