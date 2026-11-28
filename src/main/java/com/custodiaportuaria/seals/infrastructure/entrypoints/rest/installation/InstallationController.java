package com.custodiaportuaria.seals.infrastructure.entrypoints.rest.installation;

import com.custodiaportuaria.seals.domain.usecase.installation.InstallSealUseCase;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class InstallationController {

    private final InstallSealUseCase installSeal;

    public InstallationController(InstallSealUseCase installSeal) {
        this.installSeal = installSeal;
    }

    @PostMapping("/instalaciones")
    @ResponseStatus(HttpStatus.CREATED)
    public InstallationResponse install(@Valid @RequestBody InstallationRequest request) {
        return InstallationRestMapper.toResponse(installSeal.execute(InstallationRestMapper.toDomain(request)));
    }
}
