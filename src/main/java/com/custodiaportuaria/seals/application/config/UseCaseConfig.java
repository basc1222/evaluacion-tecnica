package com.custodiaportuaria.seals.application.config;

import com.custodiaportuaria.seals.domain.gateway.CustodyEventRepositoryGateway;
import com.custodiaportuaria.seals.domain.gateway.InstallationRepositoryGateway;
import com.custodiaportuaria.seals.domain.gateway.PrecaGateway;
import com.custodiaportuaria.seals.domain.gateway.SealRepositoryGateway;
import com.custodiaportuaria.seals.domain.usecase.custodyevent.GetTraceabilityUseCase;
import com.custodiaportuaria.seals.domain.usecase.installation.InstallSealUseCase;
import com.custodiaportuaria.seals.domain.usecase.installation.SendPrecaNoticeUseCase;
import com.custodiaportuaria.seals.domain.usecase.installation.WithdrawSealUseCase;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Composition root. The domain has no Spring annotations, so each use case is wired with an explicit
 * @Bean. No business rules here.
 */
@Configuration
public class UseCaseConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public InstallSealUseCase installSealUseCase(SealRepositoryGateway sealRepository,
                                                 InstallationRepositoryGateway installationRepository) {
        return new InstallSealUseCase(sealRepository, installationRepository);
    }

    @Bean
    public WithdrawSealUseCase withdrawSealUseCase(SealRepositoryGateway sealRepository,
                                                   InstallationRepositoryGateway installationRepository,
                                                   CustodyEventRepositoryGateway eventRepository) {
        return new WithdrawSealUseCase(sealRepository, installationRepository, eventRepository);
    }

    @Bean
    public GetTraceabilityUseCase getTraceabilityUseCase(InstallationRepositoryGateway installationRepository,
                                                         CustodyEventRepositoryGateway eventRepository) {
        return new GetTraceabilityUseCase(installationRepository, eventRepository);
    }

    @Bean
    public SendPrecaNoticeUseCase sendPrecaNoticeUseCase(PrecaGateway precaGateway,
                                                         InstallationRepositoryGateway installationRepository,
                                                         Clock clock) {
        return new SendPrecaNoticeUseCase(precaGateway, installationRepository, clock);
    }
}
