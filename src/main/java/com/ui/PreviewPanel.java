package com.ui;

import com.ui.AppShell.Role;

import javax.swing.*;
import java.awt.BorderLayout;
import java.util.List;

public final class PreviewPanel extends Ui.Page {

    private record Stat(String label, String value, String sub, Ui.Kind kind) {}
    private record Detail(String label, String value) {}
    private record Data(String title, String subtitle, List<Stat> stats, String tableTitle,
                        String tableSubtitle, String[] columns, Object[][] rows, int statusColumn,
                        String detailTitle, List<Detail> details) {}

    public PreviewPanel(Role role, String page) {
        Data data = data(role, page);
        block(Ui.header("Preview / " + role.title, data.title(), data.subtitle()), 0);
        block(Ui.note("Preview mode uses sample display data only. No sign-in or database connection is used.", 900), 10);
        block(Ui.equal(16, data.stats().stream().map(s ->
                Ui.statCard(s.label(), s.value(), s.sub(), s.kind())).toArray(JComponent[]::new)), 18);

        Ui.DataTable table = new Ui.DataTable(data.columns(), data.rows());
        table.setAutoCreateRowSorter(true);
        if (data.statusColumn() >= 0) table.pills(data.statusColumn());
        Ui.Card tableCard = Ui.card(data.tableTitle(), data.tableSubtitle(),
                Ui.pill("Sample data", Ui.Tone.NEUTRAL));
        tableCard.body.add(Ui.tableView(table), BorderLayout.CENTER);

        Ui.Card detailCard = Ui.card(data.detailTitle(), "Preview information", null);
        detailCard.body.add(Ui.stack(12, data.details().stream()
                .map(d -> Ui.field(d.label(), d.value())).toArray(JComponent[]::new)), BorderLayout.NORTH);
        detailCard.body.add(Ui.note("Actions and live records are disabled in preview mode.", 250), BorderLayout.SOUTH);
        block(Ui.cols(16, new double[]{2, 1}, tableCard, detailCard), 16);
        finish();
    }

    private static Data data(Role role, String page) {
        return switch (role) {
            case ADMIN -> switch (page) {
                case "Overview" -> data("Overview", "School-wide attendance and activity.",
                        stat("Students", "248", "Enrolled this year", Ui.Kind.PEOPLE),
                        stat("Present today", "231", "93.1% attendance", Ui.Kind.CHECK),
                        stat("Absences", "9", "Students to review", Ui.Kind.CLOCK),
                        stat("At risk", "6", "Near absence limit", Ui.Kind.WARN),
                        "Today's attendance", "Latest RFID scans",
                        new String[]{"Student", "Section", "Time in", "Status"},
                        new Object[][]{{"Sample Student One", "11 TechPro C", "07:25 AM", "Present"},
                                {"Sample Student Two", "11 TechPro C", "07:31 AM", "Late"},
                                {"Juan Dela Cruz", "11 TechPro C", "—", "Absent"}}, 3,
                        "School snapshot", detail("School year", "2026–2027"), detail("Sections", "12"),
                        detail("Teachers", "18"), detail("Active RFID cards", "244"));
                case "Students" -> data("Students", "Student profiles, sections and RFID links.",
                        stat("Enrolled", "248", "Active students", Ui.Kind.PEOPLE),
                        stat("Grade 11", "126", "Six sections", Ui.Kind.BOOK),
                        stat("Grade 12", "122", "Six sections", Ui.Kind.BOOK),
                        stat("Without card", "4", "Needs assignment", Ui.Kind.CARD),
                        "Student directory", "Sample student records",
                        new String[]{"Student", "LRN", "Section", "Status", "Action"},
                        new Object[][]{{"Sample Student One", "123456789012", "11 TechPro C", "Enrolled", "View"},
                                {"Sample Student Two", "123456789013", "11 TechPro C", "Enrolled", "View"},
                                {"Juan Dela Cruz", "123456789014", "12 TechPro A", "Enrolled", "View"}}, 3,
                        "Student profile", detail("Name", "Sample Student One"), detail("LRN", "123456789012"),
                        detail("Section", "11 TechPro C"), detail("Guardian", "Not provided"));
                case "Teachers & sections" -> data("Teachers & sections", "Teacher profiles, sections and advisers.",
                        stat("Teachers", "18", "Registered profiles", Ui.Kind.PEOPLE),
                        stat("Sections", "12", "This school year", Ui.Kind.BOOK),
                        stat("Advisers", "11", "Assigned teachers", Ui.Kind.CHECK),
                        stat("Without adviser", "1", "Needs assignment", Ui.Kind.WARN),
                        "Teachers", "Sample teacher records",
                        new String[]{"Teacher", "Employee no.", "Email", "Advisory", "Action"},
                        new Object[][]{{"Ryan John D. Delos Santos", "T-0001", "rjdelossantos@example.com", "11 TechPro C", "Edit"},
                                {"Maria Santos", "T-0002", "msantos@example.com", "12 TechPro A", "Edit"}}, -1,
                        "Section details", detail("Section", "11 TechPro C"), detail("Grade", "11"),
                        detail("School year", "2026–2027"), detail("Adviser", "Ryan John D. Delos Santos"));
                case "Class schedules" -> data("Class schedules", "Weekly class times, rooms and teachers.",
                        stat("Classes today", "14", "Monday schedule", Ui.Kind.CALENDAR),
                        stat("Rooms used", "6", "Across campus", Ui.Kind.GRID),
                        stat("Teachers on duty", "9", "Scheduled today", Ui.Kind.PEOPLE),
                        stat("Conflicts", "0", "No overlaps found", Ui.Kind.CHECK),
                        "Today's classes", "Sample schedule",
                        new String[]{"Time", "Section", "Subject", "Teacher", "Room", "Action"},
                        new Object[][]{{"07:30–09:30", "11 TechPro C", "Computer Programming", "R. Delos Santos", "ICT Lab", "View"},
                                {"10:00–12:00", "12 TechPro A", "Database Systems", "M. Santos", "ICT Lab", "View"}}, -1,
                        "Schedule summary", detail("Day", "Monday"), detail("First class", "07:30 AM"),
                        detail("Last class", "04:00 PM"), detail("Room", "ICT Lab"));
                case "RFID cards" -> data("RFID cards", "Card ownership, status and recent scans.",
                        stat("Active cards", "244", "Linked to students", Ui.Kind.CARD),
                        stat("Unassigned", "4", "Available cards", Ui.Kind.GRID),
                        stat("Lost", "2", "Disabled cards", Ui.Kind.WARN),
                        stat("Scans today", "231", "Successful taps", Ui.Kind.CHECK),
                        "Card assignments", "Sample RFID records",
                        new String[]{"Card UID", "Student", "Section", "Status", "Action"},
                        new Object[][]{{"A1B2C3D4", "Sample Student One", "11 TechPro C", "Active", "Manage"},
                                {"E5F6A7B8", "Sample Student Two", "11 TechPro C", "Active", "Manage"},
                                {"C3D4E5F6", "Juan Dela Cruz", "12 TechPro A", "Lost", "Manage"}}, 3,
                        "Selected card", detail("UID", "A1B2C3D4"), detail("Student", "Sample Student One"),
                        detail("Status", "Active"), detail("Last scan", "Today, 07:25 AM"));
                case "Alerts & thresholds" -> data("Alerts & thresholds", "Absence limits and scan exceptions.",
                        stat("Unread", "6", "Needs review", Ui.Kind.WARN),
                        stat("Absence limit", "3", "Over threshold", Ui.Kind.CLOCK),
                        stat("Out of bounds", "2", "Schedule exceptions", Ui.Kind.CARD),
                        stat("Resolved", "18", "This month", Ui.Kind.CHECK),
                        "Recent alerts", "Sample notifications",
                        new String[]{"Student", "Alert", "When", "Status", "Action"},
                        new Object[][]{{"Juan Dela Cruz", "Absence limit", "Today", "Unread", "Review"},
                                {"Sample Student Two", "Out of bounds", "Yesterday", "Pending", "Review"},
                                {"Maria Reyes", "Near limit", "Yesterday", "Read", "Review"}}, 3,
                        "Threshold settings", detail("Absence limit", "10 days"), detail("Warning offset", "2 days"),
                        detail("Late grace", "15 minutes"), detail("Notifications", "Enabled"));
                case "Reports" -> reports("Admin reports", "School-wide attendance summaries and exports.");
                default -> data(page, "Preview page.", stat("Status", "Preview", "Sample data", Ui.Kind.GRID),
                        stat("Records", "—", "No database", Ui.Kind.DOC), stat("Mode", "Offline", "Read only", Ui.Kind.CHECK),
                        stat("Access", "Open", "No sign-in", Ui.Kind.PEOPLE), "Preview records", "Sample display data",
                        new String[]{"Item", "Value"}, new Object[][]{{"Preview", "Enabled"}}, -1,
                        "Preview information", detail("Mode", "Offline"), detail("Data", "Sample"));
            };
            case TEACHER -> switch (page) {
                case "Overview" -> data("Overview", "Your classes, attendance and recent scans.",
                        stat("My students", "42", "11 TechPro C", Ui.Kind.PEOPLE),
                        stat("Present", "39", "Today", Ui.Kind.CHECK),
                        stat("Absent", "2", "Students to review", Ui.Kind.CLOCK),
                        stat("Late", "1", "After grace period", Ui.Kind.WARN),
                        "Today's attendance", "Sample class records",
                        new String[]{"Student", "Time in", "Time out", "Status"},
                        new Object[][]{{"Sample Student One", "07:25 AM", "—", "Present"},
                                {"Sample Student Two", "07:31 AM", "—", "Late"},
                                {"Juan Dela Cruz", "—", "—", "Absent"}}, 3,
                        "Class snapshot", detail("Section", "11 TechPro C"), detail("Subject", "Computer Programming"),
                        detail("Room", "ICT Lab"), detail("Schedule", "Monday & Wednesday"));
                case "Class attendance" -> data("Class attendance", "Review and update attendance for your section.",
                        stat("Enrolled", "42", "Active students", Ui.Kind.PEOPLE),
                        stat("Present", "39", "Today", Ui.Kind.CHECK),
                        stat("Absent", "2", "No time in", Ui.Kind.CLOCK),
                        stat("Excused", "1", "Approved absence", Ui.Kind.CALENDAR),
                        "Class roster", "Sample attendance records",
                        new String[]{"Student", "LRN", "Time in", "Status", "Action"},
                        new Object[][]{{"Sample Student One", "123456789012", "07:25 AM", "Present", "View"},
                                {"Sample Student Two", "123456789013", "07:31 AM", "Late", "View"},
                                {"Juan Dela Cruz", "123456789014", "—", "Absent", "View"}}, 3,
                        "Attendance filters", detail("Section", "11 TechPro C"), detail("Date", "Today"),
                        detail("Status", "All records"), detail("Search", "All students"));
                case "Excused absences" -> data("Excused absences", "Approved and pending absence notes.",
                        stat("Approved", "8", "This term", Ui.Kind.CHECK),
                        stat("Pending", "2", "Needs review", Ui.Kind.WARN),
                        stat("This month", "10", "Total requests", Ui.Kind.CALENDAR),
                        stat("With notes", "3", "Supporting details", Ui.Kind.DOC),
                        "Absence requests", "Sample excused records",
                        new String[]{"Student", "Date", "Reason", "Status", "Action"},
                        new Object[][]{{"Sample Student One", "2026-11-25", "Medical appointment", "Approved", "View"},
                                {"Sample Student Two", "2026-11-26", "School event", "Pending", "View"}}, 3,
                        "Request details", detail("Student", "Sample Student One"), detail("Date", "25 November 2026"),
                        detail("Reason", "Medical appointment"), detail("Status", "Approved"));
                case "Threshold watch" -> data("Threshold watch", "Students approaching the absence limit.",
                        stat("At limit", "1", "Immediate review", Ui.Kind.WARN),
                        stat("Near limit", "3", "Within two days", Ui.Kind.CLOCK),
                        stat("Watching", "5", "Attendance concerns", Ui.Kind.PEOPLE),
                        stat("Threshold", "10", "Allowed absences", Ui.Kind.DOC),
                        "Students to watch", "Sample threshold records",
                        new String[]{"Student", "Section", "Absences", "Status", "Action"},
                        new Object[][]{{"Juan Dela Cruz", "11 TechPro C", "10", "At limit", "Review"},
                                {"Maria Reyes", "11 TechPro C", "8", "Near limit", "Review"},
                                {"Paolo Santos", "11 TechPro C", "6", "Watch", "Review"}}, 3,
                        "Threshold rules", detail("Limit", "10 absences"), detail("Warning", "8 absences"),
                        detail("Excused days", "Excluded"), detail("Review cycle", "Weekly"));
                case "Reports" -> reports("Teacher reports", "Attendance summaries for your sections.");
                default -> data(page, "Preview page.", stat("Status", "Preview", "Sample data", Ui.Kind.GRID),
                        stat("Records", "—", "No database", Ui.Kind.DOC), stat("Mode", "Offline", "Read only", Ui.Kind.CHECK),
                        stat("Access", "Open", "No sign-in", Ui.Kind.PEOPLE), "Preview records", "Sample display data",
                        new String[]{"Item", "Value"}, new Object[][]{{"Preview", "Enabled"}}, -1,
                        "Preview information", detail("Mode", "Offline"), detail("Data", "Sample"));
            };
            case STUDENT -> switch (page) {
                case "Overview" -> data("Overview", "Your attendance, schedule and excused days.",
                        stat("Attendance", "94.0%", "This term", Ui.Kind.CHECK),
                        stat("Present", "18", "Days attended", Ui.Kind.PEOPLE),
                        stat("Absent", "1", "Unexcused day", Ui.Kind.CLOCK),
                        stat("Excused", "1", "Approved day", Ui.Kind.CALENDAR),
                        "Recent attendance", "Sample personal records",
                        new String[]{"Date", "Time in", "Time out", "Status"},
                        new Object[][]{{"2026-11-27", "07:25 AM", "04:00 PM", "Present"},
                                {"2026-11-26", "—", "—", "Excused"},
                                {"2026-11-25", "07:28 AM", "04:00 PM", "Present"}}, 3,
                        "Student snapshot", detail("Name", "Sample Student One"), detail("Section", "11 TechPro C"),
                        detail("LRN", "123456789012"), detail("RFID card", "A1B2C3D4"));
                case "My attendance" -> data("My attendance", "Your daily attendance history and calendar.",
                        stat("Rate", "94.0%", "This term", Ui.Kind.CHECK),
                        stat("Present", "18", "Days attended", Ui.Kind.PEOPLE),
                        stat("Late", "1", "After grace period", Ui.Kind.WARN),
                        stat("Absent", "1", "Unexcused day", Ui.Kind.CLOCK),
                        "Attendance history", "Sample personal records",
                        new String[]{"Date", "Day", "Time in", "Time out", "Status"},
                        new Object[][]{{"2026-11-27", "Friday", "07:25 AM", "04:00 PM", "Present"},
                                {"2026-11-26", "Thursday", "—", "—", "Excused"},
                                {"2026-11-25", "Wednesday", "07:28 AM", "04:00 PM", "Present"}}, 4,
                        "Attendance summary", detail("Term", "First semester"), detail("School days", "20"),
                        detail("Attended", "19"), detail("Rate", "94.0%"));
                case "Excused days" -> data("Excused days", "Your approved and pending absence notes.",
                        stat("Excused", "1", "This term", Ui.Kind.CALENDAR),
                        stat("Pending", "0", "Awaiting review", Ui.Kind.WARN),
                        stat("Approved", "1", "Confirmed requests", Ui.Kind.CHECK),
                        stat("This month", "1", "November 2026", Ui.Kind.DOC),
                        "Excused day history", "Sample personal records",
                        new String[]{"Date", "Reason", "Status", "Action"},
                        new Object[][]{{"2026-11-26", "School event", "Approved", "View"}}, 2,
                        "Request details", detail("Date", "26 November 2026"), detail("Reason", "School event"),
                        detail("Status", "Approved"), detail("Reviewed by", "R. Delos Santos"));
                default -> data(page, "Preview page.", stat("Status", "Preview", "Sample data", Ui.Kind.GRID),
                        stat("Records", "—", "No database", Ui.Kind.DOC), stat("Mode", "Offline", "Read only", Ui.Kind.CHECK),
                        stat("Access", "Open", "No sign-in", Ui.Kind.PEOPLE), "Preview records", "Sample display data",
                        new String[]{"Item", "Value"}, new Object[][]{{"Preview", "Enabled"}}, -1,
                        "Preview information", detail("Mode", "Offline"), detail("Data", "Sample"));
            };
        };
    }

    private static Data reports(String title, String subtitle) {
        return data(title, subtitle,
                stat("Average attendance", "93.1%", "This week", Ui.Kind.CHECK),
                stat("Total absences", "9", "Today", Ui.Kind.CLOCK),
                stat("Excused absences", "8", "Today", Ui.Kind.CALENDAR),
                stat("Over the limit", "3", "Students to review", Ui.Kind.WARN),
                "Daily summary", "Attendance per section for the selected day.",
                new String[]{"Section", "Enrolled", "Attended", "Absent", "Excused", "Rate"},
                new Object[][]{{"11 TechPro C", "42", "39", "2", "1", "92.9%"},
                        {"12 TechPro A", "41", "38", "2", "1", "92.7%"}}, -1,
                "Report filters", detail("Section", "All sections"), detail("Date", "Today"),
                detail("Format", "CSV or Excel"), detail("Mode", "Preview only"));
    }

    private static Data data(String title, String subtitle, Stat s1, Stat s2, Stat s3, Stat s4,
                             String tableTitle, String tableSubtitle, String[] columns, Object[][] rows,
                             int statusColumn, String detailTitle, Detail... details) {
        return new Data(title, subtitle, List.of(s1, s2, s3, s4), tableTitle, tableSubtitle,
                columns, rows, statusColumn, detailTitle, List.of(details));
    }

    private static Stat stat(String label, String value, String sub, Ui.Kind kind) {
        return new Stat(label, value, sub, kind);
    }

    private static Detail detail(String label, String value) {
        return new Detail(label, value);
    }
}
