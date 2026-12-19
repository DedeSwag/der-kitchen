package com.der.kitchen.monitor.ablesci;

import com.der.kitchen.common.exception.BizException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.UUID;

/** 单人使用：凭据仅存于服务端私有目录，永不放入任务配置或返回给前端。 */
@Component
public class AbleSciAccountStore {
    private final Path directory;
    private final ObjectMapper mapper;

    public AbleSciAccountStore(ObjectMapper mapper,
            @Value("${ablesci.data-dir:${user.home}/.der-kitchen/ablesci}") String directory) {
        this.mapper = mapper;
        this.directory = Path.of(directory).toAbsolutePath().normalize();
    }

    // Deliberately no generated toString: this object contains a password.
    public static final class Account {
        public String id;
        public String email;
        public String password;
        public String profileId;
    }

    public record Status(boolean configured, String accountId, String email) {}

    public synchronized Status status() {
        Account account = read();
        return account == null ? new Status(false, "", "")
                : new Status(true, account.id, account.email);
    }

    public synchronized Account require(String id) {
        Account account = read();
        if (account == null) throw new BizException("请先配置科研通账号");
        if (!account.id.equals(id)) throw new BizException("科研通账号已更换，请编辑任务并重新保存");
        return account;
    }

    public synchronized Status save(String email, String password) {
        email = email.trim().toLowerCase(java.util.Locale.ROOT);
        Account old = read();
        boolean sameAccount = old != null && old.email.equals(email);
        if (password == null || password.isEmpty()) {
            if (!sameAccount) throw new BizException("首次配置或更换账号时必须填写密码");
            password = old.password;
        }
        Account account = new Account();
        account.id = sameAccount ? old.id : UUID.randomUUID().toString();
        account.email = email;
        account.password = password;
        account.profileId = sameAccount && old.password.equals(password)
                ? old.profileId : UUID.randomUUID().toString();
        Path temporary = null;
        try {
            Files.createDirectories(directory);
            restrict(directory, "rwx------");
            temporary = Files.createTempFile(directory, "account-", ".tmp");
            restrict(temporary, "rw-------");
            mapper.writeValue(temporary.toFile(), account);
            try {
                Files.move(temporary, directory.resolve("account.json"),
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, directory.resolve("account.json"), StandardCopyOption.REPLACE_EXISTING);
            }
            return status();
        } catch (IOException e) {
            throw new BizException("无法保存科研通账号，请检查私有目录写入权限");
        } finally {
            if (temporary != null) {
                try { Files.deleteIfExists(temporary); } catch (IOException ignored) { }
            }
        }
    }

    public Path profile(Account account) {
        return directory.resolve("profiles").resolve(account.profileId);
    }

    private Account read() {
        Path file = directory.resolve("account.json");
        if (!Files.exists(file)) return null;
        try {
            Account account = mapper.readValue(file.toFile(), Account.class);
            if (account == null || account.id == null || account.profileId == null) throw new IOException();
            UUID.fromString(account.id);
            UUID.fromString(account.profileId);
            if (account.email == null || account.password == null || account.password.isEmpty()) {
                throw new IOException();
            }
            return account;
        } catch (IOException | IllegalArgumentException e) {
            throw new BizException("科研通账号配置无法读取，请检查私有配置文件");
        }
    }

    private static void restrict(Path path, String permissions) throws IOException {
        if (Files.getFileStore(path).supportsFileAttributeView("posix")) {
            Files.setPosixFilePermissions(path, PosixFilePermissions.fromString(permissions));
        }
    }
}
