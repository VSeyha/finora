package com.finora.group;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/groups")
public class PublicGroupShareController {

    private final GroupService groupService;

    public PublicGroupShareController(GroupService groupService) {
        this.groupService = groupService;
    }

    @GetMapping("/{token}")
    public GroupDtos.PublicGroupShareResponse getSharedGroup(@PathVariable String token) {
        return groupService.getPublicSharedGroup(token);
    }
}
