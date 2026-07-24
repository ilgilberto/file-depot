package it.gilberto.filedepot.web;

import it.gilberto.filedepot.user.AppUserService;
import it.gilberto.filedepot.user.UserPasswordRequest;
import it.gilberto.filedepot.user.UserRequest;
import it.gilberto.filedepot.user.UserResponse;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private final AppUserService service;

    public AdminUserController(AppUserService service) {
        this.service = service;
    }

    @GetMapping
    List<UserResponse> findAll() {
        return service.findAll();
    }

    @PostMapping
    UserResponse create(@RequestBody UserRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    UserResponse update(@PathVariable long id, @RequestBody UserRequest request) {
        return service.update(id, request);
    }

    @PutMapping("/{id}/password")
    UserResponse updatePassword(@PathVariable long id, @RequestBody UserPasswordRequest request) {
        return service.updatePassword(id, request);
    }

    @DeleteMapping("/{id}")
    void delete(@PathVariable long id) {
        service.delete(id);
    }
}
