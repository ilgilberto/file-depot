package it.gilberto.filedepot.web;

import it.gilberto.filedepot.user.AppUserService;
import it.gilberto.filedepot.user.UserPasswordRequest;
import it.gilberto.filedepot.user.UserResponse;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminUserControllerTest {

    private final AppUserService service = mock(AppUserService.class);
    private final AdminUserController controller = new AdminUserController(service);

    @Test
    void updatesExistingUserPassword() {
        var request = new UserPasswordRequest("NuovaPassword1");
        var expected = new UserResponse(7L, "mario", Instant.parse("2026-07-24T12:00:00Z"));
        when(service.updatePassword(7L, request)).thenReturn(expected);

        var response = controller.updatePassword(7L, request);

        assertThat(response).isSameAs(expected);
        verify(service).updatePassword(7L, request);
    }
}
