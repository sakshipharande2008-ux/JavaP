import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Student Result Processing System (Java Swing + File Handling)
 *
 * - Enter marks for 5 subjects through text fields
 * - Calculates total, percentage, grade, CGPA and class rank
 * - Records persist in students.csv (loaded on start, saved on every change)
 * - "Save Report Cards" writes formatted report cards to report_cards.txt
 *
 * Compile: javac StudentResultApp.java
 * Run    : java StudentResultApp
 */
public class StudentResultApp extends JFrame {

    static final String[] SUBJECTS = {"Maths", "Physics", "Chemistry", "English", "Computer Sc."};
    static final int MAX_MARKS = 100;
    static final int PASS_MARK = 40;
    static final String DATA_FILE = "students.csv";
    static final String REPORT_FILE = "report_cards.txt";

    // ---------------------------------------------------------------- Model
    static class Student {
        String roll, name;
        int[] marks;
        int total, rank;
        double percentage, cgpa;
        String grade;
        boolean pass;

        Student(String roll, String name, int[] marks) {
            this.roll = roll;
            this.name = name;
            this.marks = marks;
            compute();
        }

        void compute() {
            total = 0;
            pass = true;
            double gradePoints = 0;
            for (int m : marks) {
                total += m;
                if (m < PASS_MARK) pass = false;
                gradePoints += gradePoint(m);
            }
            percentage = total * 100.0 / (marks.length * MAX_MARKS);
            cgpa = gradePoints / marks.length;          // average of 10-point subject grades
            grade = pass ? gradeFor(percentage) : "F";
        }

        static int gradePoint(int m) {
            if (m >= 90) return 10;
            if (m >= 80) return 9;
            if (m >= 70) return 8;
            if (m >= 60) return 7;
            if (m >= 50) return 6;
            if (m >= PASS_MARK) return 5;
            return 0;
        }

        static String gradeFor(double p) {
            if (p >= 90) return "A+";
            if (p >= 80) return "A";
            if (p >= 70) return "B+";
            if (p >= 60) return "B";
            if (p >= 50) return "C";
            if (p >= PASS_MARK) return "D";
            return "F";
        }

        String toCsv() {
            StringBuilder sb = new StringBuilder(roll + "," + name);
            for (int m : marks) sb.append(",").append(m);
            return sb.toString();
        }
    }

    // ---------------------------------------------------------------- State
    private final List<Student> students = new ArrayList<>();
    private final JTextField rollField = new JTextField(14);
    private final JTextField nameField = new JTextField(14);
    private final JTextField[] markFields = new JTextField[SUBJECTS.length];
    private final DefaultTableModel tableModel;
    private final JTable table;
    private final JLabel status = new JLabel(" ");

    public StudentResultApp() {
        super("Student Result Processing System");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));
        ((JComponent) getContentPane()).setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // ---- Input form (left)
        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createTitledBorder("Student Details & Marks (out of " + MAX_MARKS + ")"));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(5, 6, 5, 6);
        c.anchor = GridBagConstraints.WEST;
        int row = 0;
        addRow(form, c, row++, "Roll No:", rollField);
        addRow(form, c, row++, "Name:", nameField);
        for (int i = 0; i < SUBJECTS.length; i++) {
            markFields[i] = new JTextField(14);
            addRow(form, c, row++, SUBJECTS[i] + ":", markFields[i]);
        }

        JButton addBtn = new JButton("Add / Update");
        JButton clearBtn = new JButton("Clear");
        JButton deleteBtn = new JButton("Delete Selected");
        JPanel btns = new JPanel(new GridLayout(3, 1, 0, 6));
        btns.add(addBtn);
        btns.add(clearBtn);
        btns.add(deleteBtn);
        c.gridx = 0; c.gridy = row; c.gridwidth = 2; c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(14, 6, 6, 6);
        form.add(btns, c);
        add(form, BorderLayout.WEST);

        // ---- Results table (center)
        String[] cols = {"Rank", "Roll No", "Name", "Total", "%", "Grade", "CGPA", "Result"};
        tableModel = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int col) { return false; }
        };
        table = new JTable(tableModel);
        table.setRowHeight(24);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) loadSelectedIntoForm();
        });
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createTitledBorder("Class Result Sheet (sorted by rank)"));
        add(scroll, BorderLayout.CENTER);

        // ---- Bottom bar
        JButton saveBtn = new JButton("Save Report Cards to File");
        JButton previewBtn = new JButton("Preview Selected Report Card");
        JPanel bottom = new JPanel(new BorderLayout());
        JPanel bottomBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        bottomBtns.add(saveBtn);
        bottomBtns.add(previewBtn);
        bottom.add(bottomBtns, BorderLayout.WEST);
        bottom.add(status, BorderLayout.SOUTH);
        add(bottom, BorderLayout.SOUTH);

        // ---- Actions
        addBtn.addActionListener(e -> addOrUpdateStudent());
        clearBtn.addActionListener(e -> clearForm());
        deleteBtn.addActionListener(e -> deleteSelected());
        saveBtn.addActionListener(e -> saveReportCards());
        previewBtn.addActionListener(e -> previewSelected());

        loadFromFile();
        refreshTable();

        setSize(900, 460);
        setMinimumSize(new Dimension(800, 420));
        setLocationRelativeTo(null);
    }

    private void addRow(JPanel p, GridBagConstraints c, int row, String label, JComponent field) {
        c.gridx = 0; c.gridy = row; c.gridwidth = 1; c.fill = GridBagConstraints.NONE;
        c.insets = new Insets(5, 6, 5, 6);
        p.add(new JLabel(label), c);
        c.gridx = 1; c.fill = GridBagConstraints.HORIZONTAL;
        p.add(field, c);
    }

    // ------------------------------------------------------------- Actions
    private void addOrUpdateStudent() {
        String roll = rollField.getText().trim().replace(",", " ");
        String name = nameField.getText().trim().replace(",", " ");
        if (roll.isEmpty() || name.isEmpty()) {
            error("Roll No and Name are required.");
            return;
        }
        int[] marks = new int[SUBJECTS.length];
        for (int i = 0; i < SUBJECTS.length; i++) {
            try {
                marks[i] = Integer.parseInt(markFields[i].getText().trim());
            } catch (NumberFormatException ex) {
                error("Enter a whole number for " + SUBJECTS[i] + ".");
                markFields[i].requestFocus();
                return;
            }
            if (marks[i] < 0 || marks[i] > MAX_MARKS) {
                error(SUBJECTS[i] + " marks must be between 0 and " + MAX_MARKS + ".");
                markFields[i].requestFocus();
                return;
            }
        }

        Student existing = findByRoll(roll);
        if (existing != null) {
            int ans = JOptionPane.showConfirmDialog(this,
                    "Roll No " + roll + " already exists. Overwrite?", "Duplicate Roll No",
                    JOptionPane.YES_NO_OPTION);
            if (ans != JOptionPane.YES_OPTION) return;
            students.remove(existing);
        }
        students.add(new Student(roll, name, marks));
        saveToFile();
        refreshTable();
        clearForm();
        setStatus("Saved " + name + " (" + roll + ").");
    }

    private void deleteSelected() {
        Student s = selectedStudent();
        if (s == null) {
            error("Select a student in the table first.");
            return;
        }
        int ans = JOptionPane.showConfirmDialog(this, "Delete " + s.name + " (" + s.roll + ")?",
                "Confirm Delete", JOptionPane.YES_NO_OPTION);
        if (ans == JOptionPane.YES_OPTION) {
            students.remove(s);
            saveToFile();
            refreshTable();
            clearForm();
            setStatus("Deleted " + s.name + ".");
        }
    }

    private void previewSelected() {
        Student s = selectedStudent();
        if (s == null) {
            error("Select a student in the table first.");
            return;
        }
        JTextArea area = new JTextArea(reportCard(s));
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        area.setEditable(false);
        JOptionPane.showMessageDialog(this, new JScrollPane(area), "Report Card",
                JOptionPane.PLAIN_MESSAGE);
    }

    private void saveReportCards() {
        if (students.isEmpty()) {
            error("No students to save.");
            return;
        }
        computeRanks();
        List<Student> sorted = sortedByRank();
        try (PrintWriter out = new PrintWriter(new BufferedWriter(new FileWriter(REPORT_FILE)))) {
            for (Student s : sorted) {
                out.println(reportCard(s));
                out.println();
            }
            File f = new File(REPORT_FILE).getAbsoluteFile();
            setStatus("Report cards saved to " + f);
            JOptionPane.showMessageDialog(this, "Report cards saved to:\n" + f,
                    "Saved", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException ex) {
            error("Could not write report cards: " + ex.getMessage());
        }
    }

    // ---------------------------------------------------------- Calculation
    private void computeRanks() {
        // Standard competition ranking: equal totals share a rank (1, 2, 2, 4 ...)
        for (Student s : students) {
            int better = 0;
            for (Student o : students) if (o.total > s.total) better++;
            s.rank = better + 1;
        }
    }

    private List<Student> sortedByRank() {
        List<Student> copy = new ArrayList<>(students);
        copy.sort((a, b) -> a.rank != b.rank ? Integer.compare(a.rank, b.rank)
                                              : a.roll.compareToIgnoreCase(b.roll));
        return copy;
    }

    // ------------------------------------------------------------- Report
    private String reportCard(Student s) {
        String line = "=".repeat(48);
        StringBuilder sb = new StringBuilder();
        sb.append(line).append("\n");
        sb.append("               STUDENT REPORT CARD\n");
        sb.append(line).append("\n");
        sb.append(String.format("Roll No : %s%n", s.roll));
        sb.append(String.format("Name    : %s%n", s.name));
        sb.append("-".repeat(48)).append("\n");
        sb.append(String.format("%-20s %10s %12s%n", "Subject", "Marks", "Grade Pt"));
        sb.append("-".repeat(48)).append("\n");
        for (int i = 0; i < SUBJECTS.length; i++) {
            sb.append(String.format("%-20s %6d/%-3d %12d%n", SUBJECTS[i], s.marks[i], MAX_MARKS,
                    Student.gradePoint(s.marks[i])));
        }
        sb.append("-".repeat(48)).append("\n");
        sb.append(String.format("Total Marks : %d / %d%n", s.total, SUBJECTS.length * MAX_MARKS));
        sb.append(String.format("Percentage  : %.2f%%%n", s.percentage));
        sb.append(String.format("Grade       : %s%n", s.grade));
        sb.append(String.format("CGPA        : %.2f / 10%n", s.cgpa));
        sb.append(String.format("Class Rank  : %d of %d%n", s.rank, students.size()));
        sb.append(String.format("Result      : %s%n", s.pass ? "PASS" : "FAIL"));
        sb.append(line);
        return sb.toString();
    }

    // -------------------------------------------------------- File handling
    private void saveToFile() {
        try (PrintWriter out = new PrintWriter(new BufferedWriter(new FileWriter(DATA_FILE)))) {
            for (Student s : students) out.println(s.toCsv());
        } catch (IOException ex) {
            error("Could not save data: " + ex.getMessage());
        }
    }

    private void loadFromFile() {
        File f = new File(DATA_FILE);
        if (!f.exists()) return;
        try (BufferedReader in = new BufferedReader(new FileReader(f))) {
            String line;
            while ((line = in.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                String[] p = line.split(",");
                if (p.length != 2 + SUBJECTS.length) continue;   // skip malformed rows
                int[] marks = new int[SUBJECTS.length];
                try {
                    for (int i = 0; i < SUBJECTS.length; i++) marks[i] = Integer.parseInt(p[2 + i].trim());
                } catch (NumberFormatException ex) {
                    continue;
                }
                students.add(new Student(p[0].trim(), p[1].trim(), marks));
            }
            setStatus("Loaded " + students.size() + " record(s) from " + DATA_FILE);
        } catch (IOException ex) {
            error("Could not read " + DATA_FILE + ": " + ex.getMessage());
        }
    }

    // ------------------------------------------------------------- UI helpers
    private void refreshTable() {
        computeRanks();
        tableModel.setRowCount(0);
        for (Student s : sortedByRank()) {
            tableModel.addRow(new Object[]{s.rank, s.roll, s.name, s.total,
                    String.format("%.2f", s.percentage), s.grade,
                    String.format("%.2f", s.cgpa), s.pass ? "PASS" : "FAIL"});
        }
    }

    private Student selectedStudent() {
        int r = table.getSelectedRow();
        if (r < 0) return null;
        return findByRoll(String.valueOf(tableModel.getValueAt(r, 1)));
    }

    private void loadSelectedIntoForm() {
        Student s = selectedStudent();
        if (s == null) return;
        rollField.setText(s.roll);
        nameField.setText(s.name);
        for (int i = 0; i < SUBJECTS.length; i++) markFields[i].setText(String.valueOf(s.marks[i]));
    }

    private Student findByRoll(String roll) {
        for (Student s : students) if (s.roll.equalsIgnoreCase(roll)) return s;
        return null;
    }

    private void clearForm() {
        rollField.setText("");
        nameField.setText("");
        for (JTextField f : markFields) f.setText("");
        table.clearSelection();
        rollField.requestFocus();
    }

    private void error(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Input Error", JOptionPane.ERROR_MESSAGE);
    }

    private void setStatus(String msg) {
        status.setText(" " + msg);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new StudentResultApp().setVisible(true));
    }
}
