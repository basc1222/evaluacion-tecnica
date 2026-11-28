package com.custodiaportuaria.seals.infrastructure.entrypoints.rest.container;

import com.custodiaportuaria.seals.domain.model.custodyevent.CustodyEvent;
import com.custodiaportuaria.seals.domain.model.custodyevent.EventPage;
import com.custodiaportuaria.seals.domain.model.custodyevent.vob.PageSpec;
import com.custodiaportuaria.seals.domain.model.installation.vob.Container;
import com.custodiaportuaria.seals.domain.usecase.custodyevent.GetTraceabilityUseCase;
import com.custodiaportuaria.seals.domain.usecase.installation.WithdrawSealUseCase;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
public class ContainerController {

    private final WithdrawSealUseCase withdrawSeal;
    private final GetTraceabilityUseCase getTraceability;

    public ContainerController(WithdrawSealUseCase withdrawSeal, GetTraceabilityUseCase getTraceability) {
        this.withdrawSeal = withdrawSeal;
        this.getTraceability = getTraceability;
    }

    @PostMapping("/contenedores/{numero}/retiros")
    public WithdrawalResponse withdraw(@PathVariable("numero") String number,
                                       @Valid @RequestBody WithdrawalRequest request) {
        Container container = Container.of(number);
        CustodyEvent event = withdrawSeal.execute(container, request.readSerial(),
                ContainerRestMapper.toPhysicalState(request), request.dateTime().toInstant(), request.operatorId(),
                request.port());
        return ContainerRestMapper.toResponse(container, event);
    }

    /**
     * Always paginated. Without desde/hasta it only returns the current trip. desde+hasta ask explicitly
     * for a historical range (still paginated, size capped at PageSpec.MAX_SIZE).
     */
    @GetMapping("/contenedores/{numero}/trazabilidad")
    public ResponseEntity<TraceabilityResponse> traceability(
            @PathVariable("numero") String number,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "" + PageSpec.DEFAULT_SIZE) int size,
            @RequestParam(name = "desde", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(name = "hasta", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        Container container = Container.of(number);
        PageSpec pageSpec = PageSpec.of(page, size);
        EventPage result = getTraceability.execute(container, ContainerRestMapper.toRange(from, to), pageSpec);
        return ResponseEntity.ok()
                .header("X-Page", String.valueOf(pageSpec.page()))
                .header("X-Page-Size", String.valueOf(pageSpec.size()))
                .header("X-Has-More", String.valueOf(result.hasMore()))
                .body(ContainerRestMapper.toResponse(container, result));
    }
}
