package com.bankreconcile.audit;

import java.lang.annotation.*;
import com.bankreconcile.enums.AuditAction;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Auditable {
    AuditAction value();
}
