package it.gilberto.filedepot.security;

import it.gilberto.filedepot.config.RootAccountProperties;
import it.gilberto.filedepot.user.AppUserRepository;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class DepotUserDetailsService implements UserDetailsService {

    private final RootAccountProperties rootAccount;
    private final AppUserRepository userRepository;

    public DepotUserDetailsService(RootAccountProperties rootAccount, AppUserRepository userRepository) {
        this.rootAccount = rootAccount;
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        if (rootAccount.username().equalsIgnoreCase(username)) {
            return User.withUsername(rootAccount.username())
                    .password(rootAccount.password())
                    .roles("ROOT")
                    .build();
        }

        return userRepository.findByUsernameIgnoreCase(username)
                .map(user -> User.withUsername(user.getUsername())
                        .password(user.getPasswordHash())
                        .roles("USER")
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException("Credenziali non valide"));
    }
}
