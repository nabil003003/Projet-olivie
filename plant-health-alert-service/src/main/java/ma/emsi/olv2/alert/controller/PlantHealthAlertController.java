package ma.emsi.olv2.alert.controller;

import ma.emsi.olv2.alert.entity.PlantHealthAlert;
import ma.emsi.olv2.alert.service.PlantHealthAlertService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/alerts")
public class PlantHealthAlertController {

    private final PlantHealthAlertService service;

    public PlantHealthAlertController(PlantHealthAlertService service) {
        this.service = service;
    }

    @GetMapping
    public List<PlantHealthAlert> list(@RequestParam(required = false) String parcelleId) {
        return service.listAlerts(parcelleId);
    }

    @PatchMapping("/{id}/acknowledge")
    public PlantHealthAlert acknowledge(@PathVariable UUID id) {
        return service.acknowledge(id);
    }
}
