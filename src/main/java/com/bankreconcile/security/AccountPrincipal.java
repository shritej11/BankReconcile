package com.bankreconcile.security;

import com.bankreconcile.enums.Role;
import com.bankreconcile.model.User;
import org.springframework.security.core.authority.AuthorityUtils;

public final class AccountPrincipal extends org.springframework.security.core.userdetails.User {
    private final long version;
    private final Role role;
    private final long userId;

    public AccountPrincipal(User user) {
        super(user.getUsername(), user.getPassword(), user.isActive(), true, true, true,
                AuthorityUtils.createAuthorityList("ROLE_" + user.getRole().name()));
        version = user.getVersion();
        role = user.getRole();
        userId = user.getId();
    }

    public long getVersion() { return version; }
    public Role getRole() { return role; }
    public long getUserId() { return userId; }
}
