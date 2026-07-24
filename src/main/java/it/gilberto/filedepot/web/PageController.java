package it.gilberto.filedepot.web;

import it.gilberto.filedepot.security.SecuritySupport;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PageController {

    @GetMapping("/login")
    String login() {
        return "login";
    }

    @GetMapping({"/", "/files"})
    String files(Authentication authentication, Model model) {
        var principal = SecuritySupport.principal(authentication);
        model.addAttribute("username", principal.username());
        model.addAttribute("root", principal.root());
        return "files";
    }
}
