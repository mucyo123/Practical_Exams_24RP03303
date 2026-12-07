package com.example.a24rp03303_practical_exam;

import com.example.a24rp03303_practical_exam.model.PrintJob;
import com.example.a24rp03303_practical_exam.model.User;
import com.example.a24rp03303_practical_exam.network.SessionManager;

import org.junit.Test;

import static org.junit.Assert.*;

public class ExampleUnitTest {

    @Test
    public void hostedDomainValidation_rejectsLocalhostAndIp() {
        assertNotNull(SessionManager.validateHostedDomainUrl("http://localhost/api"));
        assertNotNull(SessionManager.validateHostedDomainUrl("http://127.0.0.1/api"));
        assertNotNull(SessionManager.validateHostedDomainUrl("http://10.0.2.2/api"));
        assertNotNull(SessionManager.validateHostedDomainUrl("http://192.168.1.50/api"));
        assertNotNull(SessionManager.validateHostedDomainUrl("not-a-url"));
    }

    @Test
    public void hostedDomainValidation_acceptsPublicDomain() {
        assertNull(SessionManager.validateHostedDomainUrl("https://campusprint24rp03303.atwebpages.com/api"));
        assertNull(SessionManager.validateHostedDomainUrl("http://myprintcentre.dx.am/api"));
        assertEquals(
                "https://example.com/api",
                SessionManager.normalizeBaseUrl("https://example.com/api///")
        );
    }

    @Test
    public void userAndJobStateHelpers_matchRoleAndLifecycleRules() {
        User staff = new User(1, "Alice Mukamana", "staff1", User.ROLE_STAFF_REQUESTER);
        User op = new User(2, "Jean Bosco", "operator1", User.ROLE_PRINT_OPERATOR);

        assertTrue(staff.isStaffRequester());
        assertFalse(staff.isPrintOperator());
        assertTrue(op.isPrintOperator());

        PrintJob pending = new PrintJob(
                10, 1, "Alice Mukamana", "Exam Paper", 4, 20,
                PrintJob.MODE_BW, "Black & White", "uploads/a.pdf", "a.pdf",
                PrintJob.STATUS_PENDING, "Pending", false, "2026-12-07 10:00:00", null
        );
        assertTrue(pending.isPending());
        assertFalse(pending.isCancelled());

        PrintJob cancelled = new PrintJob(
                11, 1, "Alice Mukamana", "Old Draft", 2, 1,
                PrintJob.MODE_COLOUR, "Colour", "uploads/b.pdf", "b.pdf",
                PrintJob.STATUS_PENDING, "Cancelled", true, "2026-12-07 10:00:00", "2026-12-07 10:05:00"
        );
        assertTrue(cancelled.isCancelled());
        assertFalse(cancelled.isPending());
    }
}
