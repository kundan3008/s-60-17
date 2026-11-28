package com.bidvelocity.auction.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class AuctionRequest {

    @NotBlank(message = "Item name is required")
    @Size(min = 2, max = 150)
    private String itemName;

    @Size(max = 500)
    private String description;

    @NotNull(message = "Starting price is required")
    @DecimalMin(value = "1.00", message = "Starting price must be at least 1.00")
    private BigDecimal startingPrice;

    @DecimalMin(value = "0.50", message = "Minimum increment must be at least 0.50")
    private BigDecimal minIncrement = BigDecimal.ONE;

    @NotNull(message = "Start time is required")
    private LocalDateTime startTime;

    @NotNull(message = "End time is required")
    private LocalDateTime endTime;

    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public BigDecimal getStartingPrice() { return startingPrice; }
    public void setStartingPrice(BigDecimal startingPrice) { this.startingPrice = startingPrice; }

    public BigDecimal getMinIncrement() { return minIncrement; }
    public void setMinIncrement(BigDecimal minIncrement) { this.minIncrement = minIncrement; }

    public LocalDateTime getStartTime() { return startTime; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }

    public LocalDateTime getEndTime() { return endTime; }
    public void setEndTime(LocalDateTime endTime) { this.endTime = endTime; }
}
