package vn.rikkei.libra;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.libra.book.Book;
import vn.rikkei.libra.book.BookRepository;
import vn.rikkei.libra.loan.Loan;
import vn.rikkei.libra.loan.LoanRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LibraHubFeatureTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private LoanRepository loanRepository;

    @Test
    void b1_timSachKhongPhanBietHoaThuongVaTheoTacGia() throws Exception {
        mvc.perform(get("/api/books").param("keyword", "holmes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].title").value("Sherlock Holmes Toàn Tập"));

        mvc.perform(get("/api/books").param("keyword", "hawking"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void b2_muonSachHanTraLa14Ngay() throws Exception {
        LocalDate today = LocalDate.now();
        mvc.perform(post("/api/loans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\": 3, \"readerEmail\": \"test@example.com\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.borrowedAt").value(today.toString()))
                .andExpect(jsonPath("$.dueDate").value(today.plusDays(14).toString()));
    }

    @Test
    void b3_traSachTangSoBanConLen1() throws Exception {
        int before = bookRepository.findById(1L).orElseThrow().getAvailableCopies();

        mvc.perform(post("/api/loans/1/return"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.returnedAt").value(LocalDate.now().toString()));

        int after = bookRepository.findById(1L).orElseThrow().getAvailableCopies();
        assertEquals(before + 1, after);
    }

    @Test
    void giaHanThanhCongVaGioiHan2Lan() throws Exception {
        LocalDate initialDue = loanRepository.findById(1L).orElseThrow().getDueDate();

        mvc.perform(post("/api/loans/1/renew"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueDate").value(initialDue.plusDays(7).toString()))
                .andExpect(jsonPath("$.renewCount").value(1));

        mvc.perform(post("/api/loans/1/renew"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueDate").value(initialDue.plusDays(14).toString()))
                .andExpect(jsonPath("$.renewCount").value(2));

        mvc.perform(post("/api/loans/1/renew"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("RENEW_LIMIT"));
    }

    @Test
    void giaHanDungNgayHomNayVanDuocPhep() throws Exception {
        Book book = bookRepository.findById(3L).orElseThrow();
        Loan dueToday = new Loan();
        dueToday.setBook(book);
        dueToday.setReaderEmail("today@example.com");
        LocalDate today = LocalDate.now();
        dueToday.setBorrowedAt(today.minusDays(14));
        dueToday.setDueDate(today);
        dueToday.setRenewCount(0);
        Loan saved = loanRepository.save(dueToday);

        mvc.perform(post("/api/loans/" + saved.getId() + "/renew"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueDate").value(today.plusDays(7).toString()))
                .andExpect(jsonPath("$.renewCount").value(1));
    }

    @Test
    void giaHanLoiNghiepVu_404_AlreadyReturned_Overdue() throws Exception {
        mvc.perform(post("/api/loans/9999/renew"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));

        mvc.perform(post("/api/loans/3/renew"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("ALREADY_RETURNED"));

        mvc.perform(post("/api/loans/2/renew"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("OVERDUE"));
    }

    @Test
    void traCuuLuotMuonBanDoc_SapXepLocStatusVaTinhPhi() throws Exception {
        mvc.perform(get("/api/readers/an.nguyen@example.com/loans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(2))
                .andExpect(jsonPath("$[0].status").value("OVERDUE"))
                .andExpect(jsonPath("$[0].overdueDays").value(6))
                .andExpect(jsonPath("$[0].lateFee").value(30000))
                .andExpect(jsonPath("$[1].id").value(1))
                .andExpect(jsonPath("$[1].status").value("ACTIVE"))
                .andExpect(jsonPath("$[1].overdueDays").value(0))
                .andExpect(jsonPath("$[1].lateFee").value(0));

        mvc.perform(get("/api/readers/an.nguyen@example.com/loans").param("status", "OVERDUE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].bookTitle").value("Sherlock Holmes Toàn Tập"));

        mvc.perform(get("/api/readers/binh.tran@example.com/loans").param("status", "RETURNED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].overdueDays").value(4))
                .andExpect(jsonPath("$[0].lateFee").value(20000));

        mvc.perform(get("/api/readers/chua.muon@example.com/loans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mvc.perform(get("/api/readers/an.nguyen@example.com/loans").param("status", "UNKNOWN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
    }
}
