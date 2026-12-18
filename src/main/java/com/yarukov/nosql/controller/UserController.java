package com.yarukov.nosql.controller;

import com.yarukov.nosql.dto.*;
import com.yarukov.nosql.model.riak.ActionEvent;
import com.yarukov.nosql.service.UserService;
import com.yarukov.nosql.service.TechnicalEventService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;


import java.util.List;


@Slf4j
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {


    private final UserService userService;
    private final TechnicalEventService eventService;


    @GetMapping
    public List<UserListItemResponse> getAllUsers() {
        return userService.getAllUsers();
    }


    @GetMapping("/{id}")
    public ResponseEntity<?> getUserProfile(@PathVariable String id) {
        return ResponseEntity.ok(userService.getUserProfile(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updateUserProfile(@PathVariable String id, @RequestBody UpdateUserRequest request,
                                               @RequestHeader(value = "X-Session-Token", required = false) String token) {

        try {
            return ResponseEntity.ok(userService.updateUserProfile(id, request, token));
        } catch (RuntimeException error) {
            eventService.recordError("USER", id, "USER_PROFILE_UPDATE_FAILED", error);
            throw error;
        }
    }


    @PostMapping("/{id}/notify")
    public ResponseEntity<?> notifyUser(@PathVariable String id, @Valid @RequestBody NotificationRequest request,
                                        @RequestHeader(value = "X-Session-Token", required = false) String token) {
        try {
            return ResponseEntity.ok(userService.sendNotification(id, request, token));
        } catch (RuntimeException error) {
            eventService.recordError("USER", id, "NOTIFICATION_FAILED", error);
            throw error;
        }
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<List<ActionEvent>> getUserHistory(@PathVariable String id) {
        return ResponseEntity.ok(userService.getUserActionHistory(id));
    }
}
