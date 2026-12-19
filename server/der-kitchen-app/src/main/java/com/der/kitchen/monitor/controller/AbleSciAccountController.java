package com.der.kitchen.monitor.controller;

import com.der.kitchen.common.result.R;
import com.der.kitchen.monitor.ablesci.AbleSciAccountStore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/monitor-tasks/ablesci-account")
@RequiredArgsConstructor
public class AbleSciAccountController {
    private final AbleSciAccountStore accounts;

    public static class SaveAccount {
        @NotBlank @Email @Size(max = 254)
        public String email;
        @Size(max = 256)
        public String password;
    }

    @GetMapping
    public R<AbleSciAccountStore.Status> get() {
        return R.ok(accounts.status());
    }

    @PutMapping
    public R<AbleSciAccountStore.Status> save(@RequestBody @Valid SaveAccount request) {
        return R.ok(accounts.save(request.email, request.password));
    }
}
