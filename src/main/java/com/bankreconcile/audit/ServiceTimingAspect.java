package com.bankreconcile.audit;

import java.util.concurrent.TimeUnit;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.*;
import org.slf4j.*;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class ServiceTimingAspect {
    private static final Logger log = LoggerFactory.getLogger(ServiceTimingAspect.class);

    @Around("execution(public * com.bankreconcile.service.*Service.*(..))")
    public Object time(ProceedingJoinPoint call) throws Throwable {
        long start = System.nanoTime();
        boolean returned = false;
        try {
            Object result = call.proceed();
            returned = true;
            return result;
        } finally {
            log.info("{} {} in {} ms", call.getSignature().toShortString(),
                    returned ? "returned" : "threw", TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
        }
    }
}
