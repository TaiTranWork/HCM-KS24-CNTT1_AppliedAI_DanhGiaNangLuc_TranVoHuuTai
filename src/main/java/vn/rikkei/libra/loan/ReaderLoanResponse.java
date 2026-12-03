package vn.rikkei.libra.loan;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public record ReaderLoanResponse(
        Long id,
        Long bookId,
        String bookTitle,
        LocalDate borrowedAt,
        LocalDate dueDate,
        LocalDate returnedAt,
        Integer renewCount,
        String status,
        long overdueDays,
        long lateFee
) {

    public static final long LATE_FEE_PER_DAY = 5000L;

    public enum Status {
        RETURNED,
        OVERDUE,
        ACTIVE
    }

    /** Gọi trong transaction: book là LAZY. */
    public static ReaderLoanResponse from(Loan loan, LocalDate today) {
        Status loanStatus;
        long overdueDays;
        if (loan.getReturnedAt() != null) {
            loanStatus = Status.RETURNED;
            overdueDays = Math.max(0L, ChronoUnit.DAYS.between(loan.getDueDate(), loan.getReturnedAt()));
        } else if (loan.getDueDate().isBefore(today)) {
            loanStatus = Status.OVERDUE;
            overdueDays = ChronoUnit.DAYS.between(loan.getDueDate(), today);
        } else {
            loanStatus = Status.ACTIVE;
            overdueDays = 0L;
        }
        long lateFee = overdueDays * LATE_FEE_PER_DAY;
        return new ReaderLoanResponse(
                loan.getId(),
                loan.getBook().getId(),
                loan.getBook().getTitle(),
                loan.getBorrowedAt(),
                loan.getDueDate(),
                loan.getReturnedAt(),
                loan.getRenewCount(),
                loanStatus.name(),
                overdueDays,
                lateFee
        );
    }
}
