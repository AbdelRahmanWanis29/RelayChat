package com.relaychat.controller;

import com.relaychat.dto.*;
import com.relaychat.service.GroupService;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/groups")
public class GroupController {
    private final GroupService groups;

    public GroupController(GroupService groups) {
        this.groups = groups;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    GroupDTO create(Principal principal, @RequestBody CreateGroupRequest request) {
        return groups.create(Long.parseLong(principal.getName()), request);
    }
}
