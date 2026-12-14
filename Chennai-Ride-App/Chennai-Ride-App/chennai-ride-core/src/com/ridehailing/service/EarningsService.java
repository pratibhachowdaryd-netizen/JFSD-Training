package com.ridehailing.service;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.user.Captain;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Tracks per-captain daily earnings, platform commission, GST, cash vs digital collections,
 * captain dues, and verifies end-of-day financial balancing to the paisa.
 */
public class EarningsService {
    public static final int COMMISSION_PERCENT = 20;
    public static final int GST_PERCENT = 5;

    /**
     * Static nested class representing one captain's earnings ledger for a given day.
     */
    public static final class DayEarnings {
        private final String captainId;
        private final String captainName;
        private final LocalDate date;
        private int ridesCompleted;
        private Money grossRideAmount = Money.ZERO;
        private Money rideCaptainEarnings = Money.ZERO;
        private Money noShowFeeEarnings = Money.ZERO;
        private Money platformCommission = Money.ZERO;
        private Money gstCollected = Money.ZERO;
        private Money cashCollected = Money.ZERO;
        private Money digitalCollected = Money.ZERO;
        private Money duesAdded = Money.ZERO;

        public DayEarnings(String captainId, String captainName, LocalDate date) {
            this.captainId = Objects.requireNonNull(captainId);
            this.captainName = Objects.requireNonNull(captainName);
            this.date = Objects.requireNonNull(date);
        }

        public String getCaptainId() {
            return captainId;
        }

        public String getCaptainName() {
            return captainName;
        }

        public LocalDate getDate() {
            return date;
        }

        public int getRidesCompleted() {
            return ridesCompleted;
        }

        public Money getGrossRideAmount() {
            return grossRideAmount;
        }

        public Money getRideCaptainEarnings() {
            return rideCaptainEarnings;
        }

        public Money getNoShowFeeEarnings() {
            return noShowFeeEarnings;
        }

        public Money getTotalCaptainEarnings() {
            return rideCaptainEarnings.plus(noShowFeeEarnings);
        }

        public Money getPlatformCommission() {
            return platformCommission;
        }

        public Money getGstCollected() {
            return gstCollected;
        }

        public Money getCashCollected() {
            return cashCollected;
        }

        public Money getDigitalCollected() {
            return digitalCollected;
        }

        public Money getDuesAdded() {
            return duesAdded;
        }

        @Override
        public String toString() {
            return String.format("%-8s %-16s | Rides: %2d | RideEarn: %10s | FeeEarn: %8s | Comm: %9s | Cash: %10s | Digital: %10s | Dues+: %9s",
                    captainId, captainName, ridesCompleted, rideCaptainEarnings, noShowFeeEarnings,
                    platformCommission, cashCollected, digitalCollected, duesAdded);
        }
    }

    private final Map<String, DayEarnings> ledger = new LinkedHashMap<>();
    private Money totalPaidByCustomers = Money.ZERO;
    private Money totalCaptainEarnings = Money.ZERO;
    private Money totalPlatformCommission = Money.ZERO;
    private Money totalGst = Money.ZERO;
    private Money totalCashCollected = Money.ZERO;
    private Money totalDigitalCollected = Money.ZERO;

    private DayEarnings getOrCreate(Captain captain, LocalDate date) {
        String key = captain.getId() + "@" + date;
        return ledger.computeIfAbsent(key, k -> new DayEarnings(captain.getId(), captain.getName(), date));
    }

    public void recordPayment(FareReceipt receipt, Captain rideCaptain, PaymentMethod method, LocalDate date) {
        Objects.requireNonNull(receipt, "Receipt cannot be null");
        Objects.requireNonNull(rideCaptain, "Ride captain cannot be null");
        Objects.requireNonNull(method, "Payment method cannot be null");
        Objects.requireNonNull(date, "Date cannot be null");

        Money netRideAmount = receipt.getNetRideAmount();
        Money rideCommission = netRideAmount.percent(COMMISSION_PERCENT);
        Money rideCaptainShare = netRideAmount.minus(rideCommission);

        DayEarnings rideDay = getOrCreate(rideCaptain, date);
        rideDay.ridesCompleted++;
        rideDay.grossRideAmount = rideDay.grossRideAmount.plus(netRideAmount);
        rideDay.rideCaptainEarnings = rideDay.rideCaptainEarnings.plus(rideCaptainShare);
        rideDay.platformCommission = rideDay.platformCommission.plus(rideCommission);
        rideDay.gstCollected = rideDay.gstCollected.plus(receipt.getGst());

        Money feesCaptainShareSum = Money.ZERO;
        Money feesCommissionSum = Money.ZERO;
        for (OutstandingFee fee : receipt.getAppliedFees()) {
            Money feeComm = fee.getAmount().percent(COMMISSION_PERCENT);
            Money feeShare = fee.getAmount().minus(feeComm);
            DayEarnings feeCaptainDay = getOrCreate(fee.getOwedToCaptain(), date);
            feeCaptainDay.noShowFeeEarnings = feeCaptainDay.noShowFeeEarnings.plus(feeShare);
            feeCaptainDay.platformCommission = feeCaptainDay.platformCommission.plus(feeComm);
            feesCaptainShareSum = feesCaptainShareSum.plus(feeShare);
            feesCommissionSum = feesCommissionSum.plus(feeComm);
        }

        Money totalPaid = receipt.getTotal();
        this.totalPaidByCustomers = this.totalPaidByCustomers.plus(totalPaid);
        this.totalCaptainEarnings = this.totalCaptainEarnings.plus(rideCaptainShare).plus(feesCaptainShareSum);
        this.totalPlatformCommission = this.totalPlatformCommission.plus(rideCommission).plus(feesCommissionSum);
        this.totalGst = this.totalGst.plus(receipt.getGst());

        if (method == PaymentMethod.CASH) {
            this.totalCashCollected = this.totalCashCollected.plus(totalPaid);
            Money dues = totalPaid.minus(rideCaptainShare);
            rideCaptain.addDues(dues);
            rideDay.cashCollected = rideDay.cashCollected.plus(totalPaid);
            rideDay.duesAdded = rideDay.duesAdded.plus(dues);
        } else {
            this.totalDigitalCollected = this.totalDigitalCollected.plus(totalPaid);
            rideDay.digitalCollected = rideDay.digitalCollected.plus(totalPaid);
        }
    }

    public boolean isBalanced() {
        Money splitSum = totalCaptainEarnings.plus(totalPlatformCommission).plus(totalGst);
        Money channelSum = totalCashCollected.plus(totalDigitalCollected);
        return totalPaidByCustomers.equals(splitSum) && totalPaidByCustomers.equals(channelSum);
    }

    public List<DayEarnings> getAllDayEarnings() {
        return Collections.unmodifiableList(new ArrayList<>(ledger.values()));
    }

    public List<DayEarnings> getEarningsForCaptain(String captainId) {
        List<DayEarnings> result = new ArrayList<>();
        for (DayEarnings de : ledger.values()) {
            if (de.getCaptainId().equals(captainId)) {
                result.add(de);
            }
        }
        return Collections.unmodifiableList(result);
    }

    public Money getTotalPaidByCustomers() {
        return totalPaidByCustomers;
    }

    public Money getTotalCaptainEarnings() {
        return totalCaptainEarnings;
    }

    public Money getTotalPlatformCommission() {
        return totalPlatformCommission;
    }

    public Money getTotalGst() {
        return totalGst;
    }

    public Money getTotalCashCollected() {
        return totalCashCollected;
    }

    public Money getTotalDigitalCollected() {
        return totalDigitalCollected;
    }

    public String formatEndOfDayReport(List<Captain> allCaptains) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== END OF DAY EARNINGS REPORT ===").append(System.lineSeparator());
        for (DayEarnings de : ledger.values()) {
            sb.append("  ").append(de).append(System.lineSeparator());
        }
        sb.append("--- Captain Current Dues Balances ---").append(System.lineSeparator());
        for (Captain c : allCaptains) {
            sb.append(String.format("  %-8s %-16s | Vehicle: %-12s | Dues Owed: %s%s",
                    c.getId(), c.getName(), c.getVehicle().getType().getDisplayName(),
                    c.getDuesOwed(), c.isBlockedForCash() ? " [BLOCKED FOR CASH]" : ""))
                    .append(System.lineSeparator());
        }
        sb.append("--- Platform Totals ---").append(System.lineSeparator());
        sb.append(String.format("  Total Paid by Customers   : %s%n", totalPaidByCustomers));
        sb.append(String.format("  Total Captain Earnings    : %s%n", totalCaptainEarnings));
        sb.append(String.format("  Total Platform Commission : %s%n", totalPlatformCommission));
        sb.append(String.format("  Total GST (5%%)            : %s%n", totalGst));
        sb.append(String.format("  Cash Collected            : %s%n", totalCashCollected));
        sb.append(String.format("  Digital Collected         : %s%n", totalDigitalCollected));
        sb.append(String.format("  Books balanced            : %s", isBalanced() ? "YES" : "NO"));
        return sb.toString();
    }
}
