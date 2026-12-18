package es.uma.weather.adviceAI;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
public class HeatAdviceController {
    private final HeatAdviceService service;

    public HeatAdviceController(HeatAdviceService service) {
        this.service = service;
    }

    /** Genera recomendaciones contextualizadas a partir de las mediciones de una zona. */
    @PostMapping("/heat-advice")
    public HeatAdviceResponse getHeatAdvice(@Valid @RequestBody HeatAdviceRequest request) {
        return service.advise(request);
    }
}
