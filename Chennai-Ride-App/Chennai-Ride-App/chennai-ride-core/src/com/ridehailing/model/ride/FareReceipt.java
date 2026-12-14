package com.ridehailing.model.ride;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.vehicle.Vehicle;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Immutable itemised fare receipt. Computes subtotal, GST, and total directly from line items
 * so totals can never disagree with individual components.
 */
public final class FareReceipt {
    public static final int GST_PERCENT = 5;
    public static final int NIGHT_SURCHARGE_PERCENT = 20;
    public static final int FREE_WAITING_MINUTES = 3;
    public static final Money FIRSTRIDE_MIN_TRIP_FARE = Money.of(100);
    public static final Money FIRSTRIDE_DISCOUNT = Money.of(50);

    private final double actualDistanceKm;
    private final long actualMinutes;
    private final long waitingMinutes;
    private final double surgeMultiplier;
    private final boolean nightRide;

    private final Money baseFare;
    private final Money distanceFare;
    private final Money timeFare;
    private final Money minimumFareAdjustment;
    private final Money fareBeforeSurge;
    private final Money waitingCharge;
    private final Money surgeCharge;
    private final Money nightCharge;
    private final Money tripFare;

    private final String couponCode;
    private final Money couponDiscount;
    private final List<OutstandingFee> appliedFees;
    private final Money previousFeesTotal;
    private final Money subtotal;
    private final Money gst;
    private final Money total;

    public FareReceipt(Vehicle vehicle, double actualDistanceKm, long actualMinutes,
                       long waitingMinutes, double surgeMultiplier, boolean nightRide,
                       String couponCode, List<OutstandingFee> previousFees) {
        Objects.requireNonNull(vehicle, "Vehicle cannot be null");
        if (actualDistanceKm < 0 || actualMinutes < 0 || waitingMinutes < 0) {
            throw new IllegalArgumentException("Distance, minutes, and waiting time cannot be negative");
        }
        if (surgeMultiplier < 1.0) {
            throw new IllegalArgumentException("Surge multiplier cannot be below 1.0: " + surgeMultiplier);
        }

        this.actualDistanceKm = actualDistanceKm;
        this.actualMinutes = actualMinutes;
        this.waitingMinutes = waitingMinutes;
        this.surgeMultiplier = surgeMultiplier;
        this.nightRide = nightRide;

        this.baseFare = vehicle.baseFare();
        this.distanceFare = vehicle.perKmRate().times(actualDistanceKm);
        this.timeFare = vehicle.perMinuteRate().times((double) actualMinutes);
        Money rawFare = this.baseFare.plus(this.distanceFare).plus(this.timeFare);
        this.fareBeforeSurge = vehicle.calculateBaseFare(actualDistanceKm, actualMinutes);
        this.minimumFareAdjustment = this.fareBeforeSurge.isGreaterThan(rawFare)
                ? this.fareBeforeSurge.minus(rawFare)
                : Money.ZERO;

        long chargeableWait = Math.max(0L, waitingMinutes - FREE_WAITING_MINUTES);
        this.waitingCharge = Money.of(chargeableWait);

        BigDecimal surgeDelta = BigDecimal.valueOf(surgeMultiplier).subtract(BigDecimal.ONE);
        this.surgeCharge = this.fareBeforeSurge.times(surgeDelta);

        this.nightCharge = nightRide
                ? this.fareBeforeSurge.plus(this.surgeCharge).percent(NIGHT_SURCHARGE_PERCENT)
                : Money.ZERO;

        this.tripFare = this.fareBeforeSurge
                .plus(this.waitingCharge)
                .plus(this.surgeCharge)
                .plus(this.nightCharge);

        String normalizedCoupon = (couponCode == null || couponCode.isBlank())
                ? null
                : couponCode.trim().toUpperCase();

        if ("FIRSTRIDE".equals(normalizedCoupon)
                && this.tripFare.isGreaterThanOrEqual(FIRSTRIDE_MIN_TRIP_FARE)) {
            Money minAllowed = vehicle.minimumFare();
            Money maxDiscount = this.tripFare.isGreaterThan(minAllowed)
                    ? this.tripFare.minus(minAllowed)
                    : Money.ZERO;
            Money discount = FIRSTRIDE_DISCOUNT.min(maxDiscount);
            this.couponCode = discount.isZero() ? null : normalizedCoupon;
            this.couponDiscount = discount;
        } else {
            this.couponCode = null;
            this.couponDiscount = Money.ZERO;
        }

        this.appliedFees = previousFees == null ? List.of() : List.copyOf(previousFees);
        Money feesSum = Money.ZERO;
        for (OutstandingFee fee : this.appliedFees) {
            feesSum = feesSum.plus(fee.getAmount());
        }
        this.previousFeesTotal = feesSum;

        this.subtotal = this.tripFare.minus(this.couponDiscount).plus(this.previousFeesTotal);
        this.gst = this.subtotal.percent(GST_PERCENT);
        this.total = this.subtotal.plus(this.gst);
    }

    public double getActualDistanceKm() {
        return actualDistanceKm;
    }

    public long getActualMinutes() {
        return actualMinutes;
    }

    public long getWaitingMinutes() {
        return waitingMinutes;
    }

    public double getSurgeMultiplier() {
        return surgeMultiplier;
    }

    public boolean isNightRide() {
        return nightRide;
    }

    public Money getBaseFare() {
        return baseFare;
    }

    public Money getDistanceFare() {
        return distanceFare;
    }

    public Money getTimeFare() {
        return timeFare;
    }

    public Money getMinimumFareAdjustment() {
        return minimumFareAdjustment;
    }

    public Money getFareBeforeSurge() {
        return fareBeforeSurge;
    }

    public Money getWaitingCharge() {
        return waitingCharge;
    }

    public Money getSurgeCharge() {
        return surgeCharge;
    }

    public Money getNightCharge() {
        return nightCharge;
    }

    public Money getTripFare() {
        return tripFare;
    }

    public String getCouponCode() {
        return couponCode;
    }

    public Money getCouponDiscount() {
        return couponDiscount;
    }

    public List<OutstandingFee> getAppliedFees() {
        return appliedFees;
    }

    public Money getPreviousFeesTotal() {
        return previousFeesTotal;
    }

    public Money getNetRideAmount() {
        return tripFare.minus(couponDiscount);
    }

    public Money getSubtotal() {
        return subtotal;
    }

    public Money getGst() {
        return gst;
    }

    public Money getTotal() {
        return total;
    }

    public String formatDetailed() {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("  Base fare                   : %s%n", baseFare));
        sb.append(String.format("  Distance (%.2f km)          : %s%n", actualDistanceKm, distanceFare));
        sb.append(String.format("  Time (%d min)               : %s%n", actualMinutes, timeFare));
        if (!minimumFareAdjustment.isZero()) {
            sb.append(String.format("  Minimum fare top-up         : %s%n", minimumFareAdjustment));
        }
        if (!waitingCharge.isZero()) {
            sb.append(String.format("  Waiting (%d min, 3 free)    : %s%n", waitingMinutes, waitingCharge));
        }
        if (!surgeCharge.isZero()) {
            sb.append(String.format("  Surge (%.1fx)                : %s%n", surgeMultiplier, surgeCharge));
        }
        if (!nightCharge.isZero()) {
            sb.append(String.format("  Night surcharge (20%%)       : %s%n", nightCharge));
        }
        sb.append(String.format("  Trip fare                   : %s%n", tripFare));
        if (!couponDiscount.isZero()) {
            sb.append(String.format("  Coupon (%-10s)         : -%s%n", couponCode, couponDiscount));
        }
        if (!previousFeesTotal.isZero()) {
            sb.append(String.format("  Previous fees               : %s%n", previousFeesTotal));
        }
        sb.append(String.format("  Subtotal                    : %s%n", subtotal));
        sb.append(String.format("  GST (5%%)                    : %s%n", gst));
        sb.append(String.format("  TOTAL                       : %s", total));
        return sb.toString();
    }

    @Override
    public String toString() {
        return formatDetailed();
    }
}
