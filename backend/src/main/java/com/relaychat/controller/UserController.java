package com.relaychat.controller;

import com.relaychat.dto.UserDTO;
import com.relaychat.repository.UserRepository;
import java.security.Principal;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserRepository users;

    public UserController(UserRepository users) {
        this.users = users;
    }

    @GetMapping
    List<UserDTO> users(Principal principal) {
        return users.findByIdNotOrderByDisplayNameAscIdAsc(Long.parseLong(principal.getName()))
            .stream().map(UserDTO::from).toList();
    }
}
