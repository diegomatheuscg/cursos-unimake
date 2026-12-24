package br.com.gestaofinanceira.service;

import br.com.gestaofinanceira.dto.wallet.CreateWalletRequest;
import br.com.gestaofinanceira.dto.wallet.WalletMemberRequest;
import br.com.gestaofinanceira.entity.Usuario;
import br.com.gestaofinanceira.entity.enums.PapelCarteira;
import br.com.gestaofinanceira.exception.ConflictException;
import br.com.gestaofinanceira.exception.ResourceNotFoundException;
import br.com.gestaofinanceira.repository.CarteiraMembroRepository;
import br.com.gestaofinanceira.repository.CarteiraRepository;
import br.com.gestaofinanceira.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WalletServiceTest {

    private static final long OWNER_ID = 1L;
    private static final String OWNER_EMAIL = "diego@unimake.com.br";

    @Mock
    private CarteiraRepository carteiraRepository;

    @Mock
    private CarteiraMembroRepository membroRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private EmailService emailService;

    @InjectMocks
    private WalletService walletService;

    @Test
    void doesNotCreateWalletWhenOwnerIsIncludedAsInitialMember() {
        Usuario owner = Usuario.builder().id(OWNER_ID).email(OWNER_EMAIL).build();
        when(usuarioRepository.findById(OWNER_ID)).thenReturn(Optional.of(owner));
        when(usuarioRepository.findByEmail(OWNER_EMAIL)).thenReturn(Optional.of(owner));
        CreateWalletRequest request = requestWithMembers(
                new WalletMemberRequest(OWNER_EMAIL, PapelCarteira.EDITOR));

        assertThatThrownBy(() -> walletService.create(OWNER_ID, request))
                .isInstanceOf(ConflictException.class)
                .hasMessage("O dono da carteira já possui acesso a ela");

        verifyNoInteractions(carteiraRepository, membroRepository);
    }

    @Test
    void validatesAllInitialMembersBeforeCreatingWallet() {
        Usuario owner = Usuario.builder().id(OWNER_ID).email(OWNER_EMAIL).build();
        Usuario member = Usuario.builder().id(2L).email("membro@example.com").build();
        when(usuarioRepository.findById(OWNER_ID)).thenReturn(Optional.of(owner));
        when(usuarioRepository.findByEmail("membro@example.com")).thenReturn(Optional.of(member));
        when(usuarioRepository.findByEmail("inexistente@example.com")).thenReturn(Optional.empty());
        CreateWalletRequest request = requestWithMembers(
                new WalletMemberRequest("membro@example.com", PapelCarteira.EDITOR),
                new WalletMemberRequest("inexistente@example.com", PapelCarteira.VIEWER));

        assertThatThrownBy(() -> walletService.create(OWNER_ID, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Usuário não encontrado");

        verifyNoInteractions(carteiraRepository, membroRepository);
    }

    private CreateWalletRequest requestWithMembers(WalletMemberRequest... members) {
        return CreateWalletRequest.builder()
                .name("Carteira compartilhada")
                .members(List.of(members))
                .build();
    }
}
