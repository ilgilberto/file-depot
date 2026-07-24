package it.gilberto.filedepot.security;

import it.gilberto.filedepot.config.RootAccountProperties;
import it.gilberto.filedepot.user.AppUser;
import it.gilberto.filedepot.user.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DepotUserDetailsServiceTest {

    private final AppUserRepository repository = mock(AppUserRepository.class);
    private final DepotUserDetailsService service = new DepotUserDetailsService(
            new RootAccountProperties("root", "$2a$12$hash"), repository);

    @Test
    void loadsRootFromYaml() {
        var details = service.loadUserByUsername("ROOT");

        assertThat(details.getUsername()).isEqualTo("root");
        assertThat(details.getAuthorities()).extracting("authority").containsExactly("ROLE_ROOT");
    }

    @Test
    void loadsApplicationUserFromDatabase() {
        when(repository.findByUsernameIgnoreCase("mario"))
                .thenReturn(Optional.of(new AppUser("mario", "$2a$12$user")));

        var details = service.loadUserByUsername("mario");

        assertThat(details.getAuthorities()).extracting("authority").containsExactly("ROLE_USER");
    }

    @Test
    void rejectsUnknownUser() {
        when(repository.findByUsernameIgnoreCase("missing")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.loadUserByUsername("missing"))
                .isInstanceOf(UsernameNotFoundException.class);
    }
}
