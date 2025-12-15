import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class TaskApp extends JFrame {

    private JTable table;
    private DefaultTableModel tableModel;
    private JButton btnLoad;
    private JButton btnAdd;
    private JLabel statusLabel;

    public TaskApp() {
        setTitle("Task Manager");
        setSize(700, 400);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        tableModel = new DefaultTableModel(
                new Object[]{"ID", "Title", "Description", "Done"}, 0
        );

        table = new JTable(tableModel);

        btnLoad = new JButton("Wczytaj Zadania");
        btnAdd = new JButton("Dodaj Zadanie");
        statusLabel = new JLabel("Gotowe");

        JPanel topPanel = new JPanel();
        topPanel.add(btnLoad);
        topPanel.add(btnAdd);

        add(topPanel, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);

        btnLoad.addActionListener(e -> {
            statusLabel.setText("Ładowanie danych... Proszę czekać.");
            btnLoad.setEnabled(false);
            new LoadTasksWorker(tableModel, statusLabel, btnLoad).execute();
        });

        btnAdd.addActionListener(e -> {
            Task task = new Task(0, "Nowe zadanie", "Opis zadania", false);
            new AddTaskWorker(task, statusLabel, () -> {
                statusLabel.setText("Odświeżanie danych...");
                btnLoad.setEnabled(false);
                new LoadTasksWorker(tableModel, statusLabel, btnLoad).execute();
            }).execute();
        });
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new TaskApp().setVisible(true));
    }
}

class Task {
    private int id;
    private String title;
    private String description;
    private boolean isDone;

    public Task(int id, String title, String description, boolean isDone) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.isDone = isDone;
    }

    public int getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public boolean isDone() { return isDone; }
}

class DBConnection {
    private static final String URL = "jdbc:mysql://localhost:3306/mvcbd";
    private static final String USER = "root";
    private static final String PASSWORD = "";

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }
}

class LoadTasksWorker extends SwingWorker<List<Task>, Void> {

    private DefaultTableModel tableModel;
    private JLabel statusLabel;
    private JButton loadButton;

    public LoadTasksWorker(DefaultTableModel tableModel, JLabel statusLabel, JButton loadButton) {
        this.tableModel = tableModel;
        this.statusLabel = statusLabel;
        this.loadButton = loadButton;
    }

    @Override
    protected List<Task> doInBackground() throws Exception {
        List<Task> tasks = new ArrayList<>();

        String sql = "SELECT * FROM tasks";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                tasks.add(new Task(
                        rs.getInt("id"),
                        rs.getString("title"),
                        rs.getString("description"),
                        rs.getBoolean("is_done")
                ));
            }
        }

        Thread.sleep(4000);
        return tasks;
    }

    @Override
    protected void done() {
        try {
            List<Task> tasks = get();
            tableModel.setRowCount(0);
            for (Task t : tasks) {
                tableModel.addRow(new Object[]{
                        t.getId(),
                        t.getTitle(),
                        t.getDescription(),
                        t.isDone()
                });
            }
            statusLabel.setText("Gotowe. Wczytano " + tasks.size() + " zadań.");
        } catch (Exception e) {
            statusLabel.setText("Błąd połączenia z bazą danych.");
        } finally {
            loadButton.setEnabled(true);
        }
    }
}

class AddTaskWorker extends SwingWorker<Boolean, Void> {

    private Task task;
    private JLabel statusLabel;
    private Runnable reloadCallback;

    public AddTaskWorker(Task task, JLabel statusLabel, Runnable reloadCallback) {
        this.task = task;
        this.statusLabel = statusLabel;
        this.reloadCallback = reloadCallback;
    }

    @Override
    protected Boolean doInBackground() throws Exception {
        String sql = "INSERT INTO tasks (title, description, is_done) VALUES (?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, task.getTitle());
            ps.setString(2, task.getDescription());
            ps.setBoolean(3, task.isDone());

            return ps.executeUpdate() == 1;
        }
    }

    @Override
    protected void done() {
        try {
            if (get()) {
                statusLabel.setText("Zadanie dodane.");
                reloadCallback.run();
            } else {
                statusLabel.setText("Nie udało się dodać zadania.");
            }
        } catch (Exception e) {
            e.printStackTrace();
            statusLabel.setText("Błąd połączenia z bazą danych.");
        }

    }
}


