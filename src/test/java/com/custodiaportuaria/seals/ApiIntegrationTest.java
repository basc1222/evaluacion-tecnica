package com.custodiaportuaria.seals;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end through HTTP + JPA + H2 with the seed loaded. The PRECA worker is disabled here.
 * Each test uses its own seed rows/containers because the application context (and the DB) is shared.
 */
@SpringBootTest(properties = "preca.worker.enabled=false")
@AutoConfigureMockMvc
class ApiIntegrationTest {

    @Autowired
    private MockMvc mvc;

    private static String installBody(String serial, String container, String declaration) {
        return """
                {"serial":"%s","contenedor":"%s","declaracion":"%s","puerto":"BUN",
                 "fecha_hora":"2026-11-19T08:00:00-05:00","operario_id":"OP-7","placa":"ABC123",
                 "conductor":{"cedula":"1032457781","nombre":"Jhon Fredy Ospina","celular":"3001234567"}}
                """.formatted(serial, container, declaration);
    }

    private static String withdrawBody(String serial, String state, String at) {
        return """
                {"serial_leido":"%s","estado_fisico":"%s","fecha_hora":"%s","operario_id":"OP-7","puerto":"BUN"}
                """.formatted(serial, state, at);
    }

    @Test
    void installAvailableSealReturns201WithPendingNoticeAndNoDriverData() throws Exception {
        mvc.perform(post("/instalaciones").contentType(MediaType.APPLICATION_JSON)
                        .content(installBody("PM-0045101", "ABCD1000001", "DEX-2026-120001")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.instalacion_id").isNotEmpty())
                .andExpect(jsonPath("$.serial").value("PM-0045101"))
                .andExpect(jsonPath("$.contenedor").value("ABCD1000001"))
                .andExpect(jsonPath("$.estado_precinto").value("INSTALADO"))
                .andExpect(jsonPath("$.aviso_preca").value("PENDIENTE"))
                .andExpect(jsonPath("$.radicado").doesNotExist())
                .andExpect(content().string(not(containsString("1032457781"))));

        // the seal is single use: a second installation of the same serial is a 409
        mvc.perform(post("/instalaciones").contentType(MediaType.APPLICATION_JSON)
                        .content(installBody("PM-0045101", "ABCD1000002", "DEX-2026-120001")))
                .andExpect(status().isConflict());
    }

    @Test
    void sealsThatCannotBeInstalledReturn409() throws Exception {
        for (String serial : new String[] {"PM-0045103", "PM-0045105", "PM-0045106", "PM-0045107", "PM-0049999"}) {
            mvc.perform(post("/instalaciones").contentType(MediaType.APPLICATION_JSON)
                            .content(installBody(serial, "ABCD2000001", "DEX-2026-120002")))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error").value("CONFLICT"))
                    .andExpect(jsonPath("$.message").value(
                            "El precinto " + serial + " no se puede instalar: no existe o no está DISPONIBLE"));
        }
    }

    @Test
    void containerWithAnotherActiveDeclarationReturns409() throws Exception {
        mvc.perform(post("/instalaciones").contentType(MediaType.APPLICATION_JSON)
                        .content(installBody("PM-0045102", "TGHU4471201", "DIM-2026-090311")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("El contenedor TGHU4471201 ya viaja con otra declaración activa distinta"));
    }

    @Test
    void invalidDataReturns422AndNeverEchoesTheCedula() throws Exception {
        String badCedula = installBody("PM-0045109", "ABCD3000001", "DEX-2026-120003").replace("1032457781", "12AB");
        mvc.perform(post("/instalaciones").contentType(MediaType.APPLICATION_JSON).content(badCedula))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().string(not(containsString("12AB"))));

        mvc.perform(post("/instalaciones").contentType(MediaType.APPLICATION_JSON)
                        .content(installBody("PM-0045109", "abcd-1", "DEX-2026-120003")))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(post("/instalaciones").contentType(MediaType.APPLICATION_JSON).content("{\"serial\":\"PM-0045109\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("La validación de la solicitud falló"))
                .andExpect(jsonPath("$.details", containsInAnyOrder(
                        "contenedor: no debe estar vacío",
                        "declaracion: no debe estar vacío",
                        "puerto: no debe estar vacío",
                        "fecha_hora: no debe ser nulo",
                        "operario_id: no debe estar vacío",
                        "placa: no debe estar vacío",
                        "conductor: no debe ser nulo")))
                .andExpect(content().string(not(containsString("container"))))
                .andExpect(content().string(not(containsString("driver"))));

        // nested field of the driver, translated with its parent
        mvc.perform(post("/instalaciones").contentType(MediaType.APPLICATION_JSON).content(
                        installBody("PM-0045109", "ABCD3000001", "DEX-2026-120003").replace("Jhon Fredy Ospina", "")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.details", contains("conductor.nombre: no debe estar vacío")));

        mvc.perform(post("/instalaciones").contentType(MediaType.APPLICATION_JSON)
                        .content(installBody("PM-0045109", "ABCD3000001", "DEX-2026-120003").replace("1032457781", "12AB")))
                .andExpect(jsonPath("$.error").value("INVALID_DATA"))
                .andExpect(jsonPath("$.message").value("Cédula del conductor inválida: se esperan de 6 a 12 dígitos"));

        mvc.perform(post("/instalaciones").contentType(MediaType.APPLICATION_JSON).content("not json"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void cleanWithdrawalReturnsRetiradoAndTheSealCannotBeInstalledAgain() throws Exception {
        // Seed: PM-0045112 INSTALADO on TCLU3398540 (DIM-2026-090502)
        mvc.perform(post("/contenedores/TCLU3398540/retiros").contentType(MediaType.APPLICATION_JSON)
                        .content(withdrawBody("PM-0045112", "INTACTO", "2026-11-19T12:00:00-05:00")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenedor").value("TCLU3398540"))
                .andExpect(jsonPath("$.serial_leido").value("PM-0045112"))
                .andExpect(jsonPath("$.resultado").value("RETIRADO"))
                .andExpect(jsonPath("$.evento_id").isNotEmpty());

        mvc.perform(post("/instalaciones").contentType(MediaType.APPLICATION_JSON)
                        .content(installBody("PM-0045112", "ABCD4000001", "DEX-2026-120004")))
                .andExpect(status().isConflict());
    }

    @Test
    void malformedReadSerialIsRecordedAsNoveltyNotRejected() throws Exception {
        // Seed: PE-0091804 INSTALADO on HLXU8120961
        String response = mvc.perform(post("/contenedores/HLXU8120961/retiros").contentType(MediaType.APPLICATION_JSON)
                        .content(withdrawBody("???-garbled", "INTACTO", "2026-11-19T13:00:00-05:00")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultado").value("NOVEDAD"))
                .andExpect(jsonPath("$.serial_leido").value("???-garbled"))
                .andReturn().getResponse().getContentAsString();

        // a terminal retry (same payload) returns the same event and does not create a second novelty
        mvc.perform(post("/contenedores/HLXU8120961/retiros").contentType(MediaType.APPLICATION_JSON)
                        .content(withdrawBody("???-garbled", "INTACTO", "2026-11-19T13:00:00-05:00")))
                .andExpect(status().isOk())
                .andExpect(content().json(response));

        mvc.perform(get("/contenedores/HLXU8120961/trazabilidad"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventos[?(@.tipo == 'NOVEDAD')]", hasSize(1)))
                .andExpect(jsonPath("$.eventos[?(@.tipo == 'NOVEDAD')].serial", contains("???-garbled")));
    }

    @Test
    void damagedSealIsANoveltyAndNoActiveInstallationIsAlsoANovelty() throws Exception {
        // Seed: PE-0091801 INSTALADO on MSKU7730412
        mvc.perform(post("/contenedores/MSKU7730412/retiros").contentType(MediaType.APPLICATION_JSON)
                        .content(withdrawBody("PE-0091801", "DANADO", "2026-11-19T14:00:00-05:00")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultado").value("NOVEDAD"));

        mvc.perform(post("/contenedores/ZZZZ9999999/retiros").contentType(MediaType.APPLICATION_JSON)
                        .content(withdrawBody("PM-0045111", "INTACTO", "2026-11-19T14:00:00-05:00")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultado").value("NOVEDAD"));
    }

    @Test
    void withdrawalWithEmptyFieldsOrInvalidPhysicalStateReturns422() throws Exception {
        mvc.perform(post("/contenedores/TGHU4471201/retiros").contentType(MediaType.APPLICATION_JSON)
                        .content(withdrawBody("PM-0045103", "ROTO", "2026-11-19T12:00:00-05:00")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.details", contains("estado_fisico: tiene un formato inválido")));
        mvc.perform(post("/contenedores/TGHU4471201/retiros").contentType(MediaType.APPLICATION_JSON)
                        .content(withdrawBody("", "INTACTO", "2026-11-19T12:00:00-05:00")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.details", contains("serial_leido: no debe estar vacío")));
        mvc.perform(post("/contenedores/bad/retiros").contentType(MediaType.APPLICATION_JSON)
                        .content(withdrawBody("PM-0045103", "INTACTO", "2026-11-19T12:00:00-05:00")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(
                        "Número de contenedor inválido: 'bad'. Formato esperado: 4 letras mayúsculas seguidas de 7 dígitos"));
    }

    @Test
    void traceabilityIsPaginatedAndOrderedByDate() throws Exception {
        // Seed: TGHU4471201 has two installation events (06:12:40 and 06:13:05 Bogota time)
        mvc.perform(get("/contenedores/TGHU4471201/trazabilidad").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Has-More", "true"))
                .andExpect(header().string("X-Page-Size", "1"))
                .andExpect(jsonPath("$.contenedor").value("TGHU4471201"))
                .andExpect(jsonPath("$.eventos.length()").value(1))
                .andExpect(jsonPath("$.eventos[0].serial").value("PM-0045103"))
                .andExpect(jsonPath("$.eventos[0].tipo").value("INSTALACION"))
                .andExpect(jsonPath("$.eventos[0].fecha_hora").value("2026-11-17T11:12:40Z"))
                .andExpect(jsonPath("$.eventos[0].detalle").value("Instalación de semilla con la declaración DEX-2026-118204"));

        mvc.perform(get("/contenedores/TGHU4471201/trazabilidad").param("size", "1").param("page", "1"))
                .andExpect(header().string("X-Has-More", "false"))
                .andExpect(jsonPath("$.eventos[0].serial").value("PM-0045104"));
    }

    @Test
    void traceabilityDefaultsToTheCurrentTripAndHistoryNeedsAnExplicitRange() throws Exception {
        // Seed: SEGU6044176 had PM-0045110 (DEX-2026-116880, Nov 5) and now PE-0091806 (DEX-2026-118402, Nov 19)
        mvc.perform(get("/contenedores/SEGU6044176/trazabilidad"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventos.length()").value(1))
                .andExpect(jsonPath("$.eventos[0].serial").value("PE-0091806"));

        mvc.perform(get("/contenedores/SEGU6044176/trazabilidad")
                        .param("desde", "2026-11-01T00:00:00Z").param("hasta", "2026-11-30T00:00:00Z"))
                .andExpect(jsonPath("$.eventos.length()").value(2))
                .andExpect(jsonPath("$.eventos[0].serial").value("PM-0045110"));
    }

    @Test
    void traceabilityRejectsUnboundedOrInvalidRequests() throws Exception {
        mvc.perform(get("/contenedores/TGHU4471201/trazabilidad").param("size", "100000"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("Tamaño de página inválido: 100000. Debe estar entre 1 y 200"));
        mvc.perform(get("/contenedores/TGHU4471201/trazabilidad").param("page", "-1"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(get("/contenedores/TGHU4471201/trazabilidad").param("desde", "2026-11-01T00:00:00Z"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("Campo obligatorio ausente o vacío: hasta"));
        mvc.perform(get("/contenedores/TGHU4471201/trazabilidad").param("size", "abc"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(get("/contenedores/NOEXISTE/trazabilidad"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void unknownContainerHasEmptyTraceability() throws Exception {
        mvc.perform(get("/contenedores/QQQQ0000000/trazabilidad"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventos.length()").value(0));
    }
}
