import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;

public class Som {
    final JFrame frame = new JFrame("Som · YouTube para áudio");
    final JTextField link = new JTextField();
    final JComboBox<String> format = new JComboBox<>(new String[]{"MP3 · 320 kb/s", "Áudio original · sem reconversão"});
    final JButton folder = new JButton(), download = new JButton("Baixar música");
    final JTextArea log = new JTextArea(7, 50);
    final JLabel status = new JLabel("Pronto para baixar");
    Path dest = Path.of(System.getProperty("user.home"), "Music", "Som");

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
            catch (Exception ignored) {}
            new Som().show();
        });
    }

    void show() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(new EmptyBorder(24, 24, 24, 24));
        JLabel title = new JLabel("Baixar música");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 28f));
        folder.setText(dest.toString());
        folder.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser(dest.toFile());
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (chooser.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
                dest = chooser.getSelectedFile().toPath();
                folder.setText(dest.toString());
            }
        });
        download.addActionListener(e -> start());
        log.setEditable(false);
        log.setLineWrap(true);
        log.setWrapStyleWord(true);
        for (JComponent item : List.of(title, new JLabel("Link do YouTube"), link,
                new JLabel("Formato"), format, new JLabel("Salvar em"), folder, download, status, new JScrollPane(log))) {
            item.setAlignmentX(Component.LEFT_ALIGNMENT);
            if (!(item instanceof JScrollPane)) item.setMaximumSize(new Dimension(Integer.MAX_VALUE, item.getPreferredSize().height + 4));
            panel.add(item);
            panel.add(Box.createVerticalStrut(7));
        }
        frame.setContentPane(panel);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.getRootPane().setDefaultButton(download);
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    static boolean valid(String input) {
        try {
            URI uri = URI.create(input);
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getUserInfo() == null && uri.getHost() != null
                && Set.of("youtube.com","www.youtube.com","m.youtube.com","music.youtube.com","youtu.be").contains(uri.getHost().toLowerCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) { return false; }
    }

    void start() {
        String url = link.getText().strip();
        if (!valid(url)) { status.setText("Cole um link HTTPS do YouTube."); return; }
        boolean mp3 = format.getSelectedIndex() == 0;
        Path target = dest;
        for (JComponent c : List.of(download, link, format, folder)) c.setEnabled(false);
        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        log.setText("");
        status.setText("Baixando e verificando o áudio…");
        new SwingWorker<Path,String>() {
            protected Path doInBackground() throws Exception {
                return fetch(url, target, mp3, line -> publish(line));
            }
            protected void process(List<String> lines) {
                for (String line : lines) log.append(line + "\n");
                if (log.getDocument().getLength() > 24000) log.replaceRange("", 0, 12000);
                log.setCaretPosition(log.getDocument().getLength());
            }
            protected void done() {
                try { Path saved = get(); status.setText("Música salva"); log.append("\n" + saved); }
                catch (Exception ex) {
                    status.setText("Falha ao salvar a música");
                    Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                    log.append("\n" + cause.getMessage());
                }
                frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
                for (JComponent c : List.of(download, link, format, folder)) c.setEnabled(true);
            }
        }.execute();
    }

    static Path fetch(String url, Path dest, boolean mp3, Consumer<String> log) throws Exception {
        Files.createDirectories(dest);
        Path temp = Files.createTempDirectory(dest, ".som-");
        try {
            run(temp, log, "yt-dlp", "--ignore-config", "--no-playlist", "--match-filter", "!is_live",
                "--abort-on-unavailable-fragments", "--fragment-retries", "10", "--retries", "10",
                "--newline", "--windows-filenames", "-f", "bestaudio", "-o", "%(title).90B [%(id)s].%(ext)s", "--", url);
            Path source;
            try (var files = Files.list(temp)) {
                List<Path> items = files.toList();
                if (items.size() != 1 || !Files.isRegularFile(items.get(0)) || items.get(0).toString().endsWith(".part"))
                    throw new IOException("Nenhuma faixa completa disponível. Escolha um vídeo gravado.");
                source = items.get(0);
            }
            return finish(source, dest, mp3, log);
        } finally {
            try (var paths = Files.walk(temp)) {
                for (Path p : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
            }
        }
    }

    static Path finish(Path source, Path dest, boolean mp3, Consumer<String> log) throws Exception {
        String name = source.getFileName().toString();
        String stem = name.substring(0, name.lastIndexOf('.'));
        String ext = mp3 ? ".mp3" : name.substring(name.lastIndexOf('.'));
        Path work = source.getParent(), result = source;
        if (mp3) {
            log.accept("Convertendo para MP3 a 320 kb/s…");
            result = Files.createTempFile(work, "audio-", ".mp3");
            run(work, log, "ffmpeg", "-nostdin", "-v", "error", "-xerror", "-err_detect", "explode",
                "-i", source.toString(), "-map", "0:a:0", "-c:a", "libmp3lame", "-b:a", "320k", "-y", result.toString());
        }
        log.accept("Verificando a faixa inteira…");
        run(work, log, "ffmpeg", "-nostdin", "-v", "error", "-xerror", "-err_detect", "explode",
            "-i", result.toString(), "-map", "0:a:0", "-f", "null", "-");
        for (int copy = 1;; copy++) {
            Path target = dest.resolve(stem + (copy == 1 ? "" : " (" + copy + ")") + ext);
            try { return Files.move(result, target); }
            catch (FileAlreadyExistsException ex) { /* Preserve a previous download. */ }
        }
    }

    static void run(Path dir, Consumer<String> log, String... command) throws Exception {
        ProcessBuilder builder = new ProcessBuilder(command).directory(dir.toFile()).redirectErrorStream(true);
        Process p;
        try { p = builder.start(); }
        catch (IOException ex) { throw new IOException("Não consegui abrir " + command[0] + ". Execute Preparar-Windows.cmd e reabra o aplicativo.", ex); }
        try (var reader = p.inputReader(StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) log.accept(line);
            if (p.waitFor() != 0) throw new IOException(command[0] + " interrompeu a operação. Veja a mensagem acima.");
        } finally { p.destroy(); }
    }
}
