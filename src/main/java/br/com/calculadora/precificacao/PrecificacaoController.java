package br.com.calculadora.precificacao;

import br.com.calculadora.precificacao.dto.PrecificacaoRequest;
import br.com.calculadora.precificacao.dto.ResultadoPrecificacao;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Camada HTTP: recebe o JSON, valida (@Valid) e repassa ao Service.
 * O controller NÃO faz contas.
 */
@RestController
@RequestMapping("/api/precificacao")
public class PrecificacaoController {

    private final PrecificacaoService service;

    // Injeção de dependência pelo construtor: o Spring cria o Service e entrega aqui.
    public PrecificacaoController(PrecificacaoService service) {
        this.service = service;
    }

    @PostMapping("/calcular")
    public ResultadoPrecificacao calcular(@Valid @RequestBody PrecificacaoRequest request) {
        return service.calcular(request);
    }
}