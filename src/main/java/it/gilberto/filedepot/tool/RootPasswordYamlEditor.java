package it.gilberto.filedepot.tool;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;

/**
 * Utility Swing indipendente dal contesto Spring che genera un hash BCrypt e lo scrive
 * nella proprietà app.root.password di application.yaml.
 */
public final class RootPasswordYamlEditor {

    private static final Color PRIMARY = new Color(77, 93, 232);
    private static final Color BACKGROUND = new Color(246, 248, 252);

    private final JFrame frame = new JFrame("File Depot · Password root");
    private final JTextField yamlPath = new JTextField();
    private final JPasswordField password = new JPasswordField();
    private final JPasswordField confirmation = new JPasswordField();
    private final JTextArea status = new JTextArea();

    private RootPasswordYamlEditor(Path initialPath) {
        buildUi(initialPath);
    }

    public static void main(String[] args) {
        setSystemLookAndFeel();
        var initialPath = args.length > 0
                ? Path.of(args[0])
                : Path.of("src/main/resources/application.yaml");
        SwingUtilities.invokeLater(() -> new RootPasswordYamlEditor(initialPath).show());
    }

    private static void setSystemLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // Il look & feel predefinito di Swing rimane sempre disponibile.
        }
    }

    private void buildUi(Path initialPath) {
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setMinimumSize(new Dimension(680, 440));
        frame.setLocationByPlatform(true);

        var root = new JPanel(new BorderLayout(0, 18));
        root.setBackground(BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(24, 28, 24, 28));

        var title = new JLabel("Aggiorna la password root");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 24f));
        var subtitle = new JLabel("La password viene trasformata in un hash BCrypt non reversibile (strength 12).");
        subtitle.setForeground(new Color(95, 104, 124));
        var heading = new JPanel(new BorderLayout(0, 5));
        heading.setOpaque(false);
        heading.add(title, BorderLayout.NORTH);
        heading.add(subtitle, BorderLayout.SOUTH);
        root.add(heading, BorderLayout.NORTH);

        var form = new JPanel(new GridBagLayout());
        form.setBackground(Color.WHITE);
        form.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(225, 229, 238)),
                BorderFactory.createEmptyBorder(20, 20, 20, 20)));

        yamlPath.setText(initialPath.toAbsolutePath().normalize().toString());
        addRow(form, 0, "application.yaml", pathPanel());
        addRow(form, 1, "Nuova password", password);
        addRow(form, 2, "Conferma password", confirmation);

        status.setEditable(false);
        status.setLineWrap(true);
        status.setWrapStyleWord(true);
        status.setBackground(new Color(248, 249, 252));
        status.setText("Seleziona il file YAML e inserisci due volte la nuova password.");
        var scroll = new JScrollPane(status);
        scroll.setPreferredSize(new Dimension(100, 72));
        addRow(form, 3, "Esito", scroll);
        root.add(form, BorderLayout.CENTER);

        var save = new JButton("Genera hash e aggiorna YAML");
        save.setBackground(PRIMARY);
        save.setForeground(Color.RED);
        save.setFocusPainted(false);
        save.setFont(save.getFont().deriveFont(Font.BOLD));
        save.addActionListener(event -> updateYaml());
        var actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        actions.setOpaque(false);
        actions.add(save);
        root.add(actions, BorderLayout.SOUTH);

        frame.setContentPane(root);
        frame.pack();
    }

    private JPanel pathPanel() {
        var panel = new JPanel(new BorderLayout(8, 0));
        panel.setOpaque(false);
        panel.add(yamlPath, BorderLayout.CENTER);
        var browse = new JButton("Sfoglia…");
        browse.addActionListener(event -> chooseYaml());
        panel.add(browse, BorderLayout.EAST);
        return panel;
    }

    private void addRow(JPanel panel, int row, String labelText, java.awt.Component component) {
        var labelConstraints = new GridBagConstraints();
        labelConstraints.gridx = 0;
        labelConstraints.gridy = row;
        labelConstraints.anchor = GridBagConstraints.NORTHWEST;
        labelConstraints.insets = new Insets(8, 0, 12, 18);
        var label = new JLabel(labelText);
        label.setFont(label.getFont().deriveFont(Font.BOLD));
        panel.add(label, labelConstraints);

        var fieldConstraints = new GridBagConstraints();
        fieldConstraints.gridx = 1;
        fieldConstraints.gridy = row;
        fieldConstraints.weightx = 1;
        fieldConstraints.fill = GridBagConstraints.HORIZONTAL;
        fieldConstraints.insets = new Insets(4, 0, 12, 0);
        panel.add(component, fieldConstraints);
    }

    private void chooseYaml() {
        var chooser = new JFileChooser();
        chooser.setDialogTitle("Seleziona application.yaml");
        chooser.setSelectedFile(Path.of(yamlPath.getText()).toFile());
        if (chooser.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
            yamlPath.setText(chooser.getSelectedFile().toPath().toAbsolutePath().normalize().toString());
        }
    }

    private void updateYaml() {
        var first = password.getPassword();
        var second = confirmation.getPassword();
        try {
            if (first.length < 8) {
                throw new IllegalArgumentException("La password deve contenere almeno 8 caratteri.");
            }
            if (!java.util.Arrays.equals(first, second)) {
                throw new IllegalArgumentException("Le due password non coincidono.");
            }

            var path = Path.of(yamlPath.getText()).toAbsolutePath().normalize();
            if (!Files.isRegularFile(path)) {
                throw new IllegalArgumentException("Il file application.yaml selezionato non esiste.");
            }

            var encoder = new BCryptPasswordEncoder(12);
            var hash = encoder.encode(new String(first));
            replaceRootPassword(path, hash);
            status.setText("Password aggiornata correttamente in:\n" + path + "\n\nHash: " + hash);
            password.setText("");
            confirmation.setText("");
            JOptionPane.showMessageDialog(frame, "Password root aggiornata.", "Operazione completata", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception exception) {
            status.setText("Errore: " + exception.getMessage());
            JOptionPane.showMessageDialog(frame, exception.getMessage(), "Aggiornamento non riuscito", JOptionPane.ERROR_MESSAGE);
        } finally {
            java.util.Arrays.fill(first, '\0');
            java.util.Arrays.fill(second, '\0');
        }
    }

    static void replaceRootPassword(Path yaml, String hash) throws Exception {
        var lines = new ArrayList<>(Files.readAllLines(yaml, StandardCharsets.UTF_8));
        var inApp = false;
        var inRoot = false;
        var replaced = false;

        for (var index = 0; index < lines.size(); index++) {
            var line = lines.get(index);
            var trimmed = line.strip();
            var indentation = indentation(line);

            if (!trimmed.isEmpty() && !trimmed.startsWith("#") && indentation == 0) {
                inApp = trimmed.equals("app:");
                inRoot = false;
                continue;
            }
            if (inApp && !trimmed.isEmpty() && !trimmed.startsWith("#") && indentation == 2) {
                inRoot = trimmed.equals("root:");
                continue;
            }
            if (inApp && inRoot && indentation == 4 && trimmed.startsWith("password:")) {
                lines.set(index, "    password: '" + hash.replace("'", "''") + "'");
                replaced = true;
                break;
            }
        }

        if (!replaced) {
            throw new IllegalStateException("Proprietà app.root.password non trovata nel file YAML.");
        }
        Files.write(yaml, lines, StandardCharsets.UTF_8);
    }

    private static int indentation(String line) {
        var count = 0;
        while (count < line.length() && line.charAt(count) == ' ') {
            count++;
        }
        return count;
    }

    private void show() {
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }
}
