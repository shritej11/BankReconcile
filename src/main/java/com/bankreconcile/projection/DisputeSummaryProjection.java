package com.bankreconcile.projection;

import com.bankreconcile.enums.DisputeStatus;

public interface DisputeSummaryProjection {

    DisputeStatus getStatus();

    Long getRecordCount();
}