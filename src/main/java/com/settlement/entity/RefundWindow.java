package com.settlement.entity;

import java.time.Instant;

/**
 * The optional refund window of one settlement run.
 *
 * <p>When the feed carries {@code refundWindowDays}, a refund is allowed as long as the
 * exact number of elapsed seconds between the original purchase and the refund is not
 * greater than {@code days * 86_400}. Equality is allowed. Only the two
 * {@link Instant}s are compared, so calendar systems and time zone offsets
 * ({@code Z} versus {@code +03:30}) can never influence the decision.</p>
 *
 * <p>Without a window ({@link #unlimited()}) every refund is inside the window.</p>
 */
public final class RefundWindow {

    /** Smallest window the feed contract allows. */
    public static final int MIN_DAYS = 1;
    /** Largest window the feed contract allows. */
    public static final int MAX_DAYS = 365;

    private static final long SECONDS_PER_DAY = 86_400L;

    private final Integer days;

    private RefundWindow(Integer days) {
        this.days = days;
    }

    /** No window: the age of a purchase never rejects a refund. */
    public static RefundWindow unlimited() {
        return new RefundWindow(null);
    }

    /**
     * @param days the {@code refundWindowDays} of the feed, may be {@code null}
     * @return a window enforcing {@code days}, or {@link #unlimited()} for {@code null}
     * @throws IllegalArgumentException when {@code days} is outside {@value #MIN_DAYS}
     *                                  to {@value #MAX_DAYS}
     */
    public static RefundWindow ofDays(Integer days) {
        if (days == null) {
            return unlimited();
        }
        if (days < MIN_DAYS || days > MAX_DAYS) {
            throw new IllegalArgumentException(
                    "refundWindowDays must be between " + MIN_DAYS + " and " + MAX_DAYS + " but was " + days);
        }
        return new RefundWindow(days);
    }

    public boolean isEnforced() {
        return this.days != null;
    }

    /** @return the configured window in days, or {@code null} when unlimited */
    public Integer days() {
        return this.days;
    }

    /**
     * @return {@code true} when a refund that happens at {@code refundInstant} is still
     *         inside the window of a purchase made at {@code purchaseInstant}
     */
    public boolean allows(Instant purchaseInstant, Instant refundInstant) {
        if (this.days == null) {
            return true;
        }
        long elapsedSeconds = refundInstant.getEpochSecond() - purchaseInstant.getEpochSecond();
        long windowSeconds = (long) this.days * SECONDS_PER_DAY;
        return elapsedSeconds <= windowSeconds;
    }
}
