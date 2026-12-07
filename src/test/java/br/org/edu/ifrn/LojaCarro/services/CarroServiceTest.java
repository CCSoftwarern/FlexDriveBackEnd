package br.org.edu.ifrn.LojaCarro.services;

import br.org.edu.ifrn.LojaCarro.CarroException;
import br.org.edu.ifrn.LojaCarro.model.Carro;
import br.org.edu.ifrn.LojaCarro.repository.CarroRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CarroServiceTest {

    
    @Mock
    private CarroRepository carroRepository;

    
    
    @Mock
    private LogService logService;

    
    @InjectMocks
    private CarroService carroService;

    
    private Carro carroValido() {
        Carro carro = new Carro();
        carro.setMarca("Chevrolet");
        carro.setModelo("Onix");
        carro.setAno(2024);
        carro.setAnofabricacao(2024);
        carro.setCor("Prata");
        carro.setQuilometragem(0);
        carro.setTipoCombustivel("Flex");
        carro.setTipoTransmissao("Automática");
        carro.setPreco(95000.0);
        carro.setSituacao("DISPONIVEL");
        return carro;
    }

    @Test
    void deveCadastrarCarro() {
        Carro entrada = carroValido();

        
        Carro salvo = carroValido();
        salvo.setId(10L);
        when(carroRepository.save(entrada)).thenReturn(salvo);

        Carro resultado = carroService.save(entrada);

        
        assertNotNull(resultado);
        assertEquals(10L, resultado.getId());
        assertEquals("Onix", resultado.getModelo());
        assertEquals(95000.0, resultado.getPreco());
        verify(carroRepository, times(1)).save(entrada);
    }

    @Test
    void deveRejeitarCadastroComModeloVazio() {
        Carro carro = carroValido();
        carro.setModelo(" ");

        
        CarroException erro = assertThrows(CarroException.class, () -> carroService.save(carro));

        assertTrue(erro.getMessage().contains("modelo"));
        verify(carroRepository, never()).save(any(Carro.class));
        verifyNoInteractions(logService);
    }

    @Test
    void deveAtualizarCarro() {
        Carro carro = carroValido();
        carro.setId(20L);
        carro.setPreco(89000.0);

        
        when(carroRepository.existsById(20L)).thenReturn(true);
        when(carroRepository.save(carro)).thenReturn(carro);

        Carro resultado = carroService.update(carro);

        assertEquals(20L, resultado.getId());
        assertEquals(89000.0, resultado.getPreco());
        verify(carroRepository).save(carro);
    }

    @Test
    void deveRejeitarAtualizacaoSemId() {
        Carro carro = carroValido();

        
        CarroException erro = assertThrows(CarroException.class, () -> carroService.update(carro));

        assertTrue(erro.getMessage().contains("não pode ser nulo"));
        verify(carroRepository, never()).save(any(Carro.class));
    }

    @Test
    void deveRejeitarModeloVazioNaBusca() {
        
        CarroException erro = assertThrows(CarroException.class, () -> carroService.findByModelo("   "));

        assertTrue(erro.getMessage().contains("não pode estar vazio"));
        verify(carroRepository, never()).findFirstByModelo(anyString());
    }

    @Test
    void deveRejeitarCorVaziaNaAtualizacao() {
        
        Carro carro = carroValido();
        carro.setId(30L);
        carro.setCor(" ");

        when(carroRepository.existsById(30L)).thenReturn(true);

        CarroException erro = assertThrows(CarroException.class, () -> carroService.update(carro));

        assertTrue(erro.getMessage().contains("cor"));
        verify(carroRepository, never()).save(any(Carro.class));
    }
}
