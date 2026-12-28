package daunleak.base.manager;

import daunleak.base.utils.annotation.IMinecraft;
import javazoom.jl.player.Player;

import java.io.BufferedInputStream;
import java.io.InputStream;
import java.util.concurrent.CompletableFuture;

public class MenuMusicManager implements IMinecraft {

    private static final MenuMusicManager INSTANCE = new MenuMusicManager();

    private static final String MENU_MUSIC_PATH = "/assets/client/sound/mainmenu.mp3";
    private static final float VOLUME = 0.6f;

    private Player currentPlayer;
    private boolean shouldPlay = false;
    private Thread musicThread;

    private MenuMusicManager() {}

    public static MenuMusicManager get() {
        return INSTANCE;
    }

    public void init() {

    }

    public void start() {
        if (shouldPlay) {
            return;
        }

        shouldPlay = true;

        CompletableFuture.runAsync(this::playMusicLoop);
    }

    public void stop() {
        shouldPlay = false;

        if (currentPlayer != null) {
            try {
                currentPlayer.close();
            } catch (Exception e) {

            }
            currentPlayer = null;
        }

        if (musicThread != null && musicThread.isAlive()) {
            musicThread.interrupt();
            musicThread = null;
        }
    }

    private void playMusicLoop() {
        musicThread = Thread.currentThread();

        while (shouldPlay) {
            try {
                InputStream inputStream = MenuMusicManager.class.getResourceAsStream(MENU_MUSIC_PATH);

                if (inputStream == null) {
                    System.err.println("Menu music file not found: " + MENU_MUSIC_PATH);
                    shouldPlay = false;
                    break;
                }

                BufferedInputStream bufferedStream = new BufferedInputStream(inputStream);
                currentPlayer = new Player(bufferedStream);

                currentPlayer.play();

                currentPlayer.close();
                currentPlayer = null;

                if (shouldPlay) {
                    Thread.sleep(100);
                }

            } catch (InterruptedException e) {

                break;
            } catch (Exception e) {
                System.err.println("Error playing menu music: " + e.getMessage());
                e.printStackTrace();

                try {
                    Thread.sleep(1000);
                } catch (InterruptedException ie) {
                    break;
                }
            }
        }

        musicThread = null;
    }

    public void tick() {

    }

    public boolean isPlaying() {
        return shouldPlay;
    }
}
