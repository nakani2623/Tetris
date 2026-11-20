package tetris.graphics;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import tetris.controller.input.KeyBinds;
import tetris.graphics.configPage.ConfigPane;
import tetris.graphics.gameActive.BoardPane;
import tetris.graphics.gameActive.GamePane;
import tetris.graphics.gameActive.HoldPane;
import tetris.graphics.gameActive.NextQueuePane;
import tetris.graphics.gameActive.ScorePane;
import tetris.graphics.gameActive.SpinClearPane;

/**
 * Manages In-Game contents, including a gameboard
 */
public class GameWindow {
    private final GamePane gamePane = new GamePane();
    private final MenuPane menuPane;
    private final SinglePlayerPane singlePlayerPane;
    private final ConfigPane configPane ;
    private final Scene scene;

    public GameWindow(KeyBinds keyBinds) {
        menuPane = new MenuPane(keyBinds);
        singlePlayerPane = new SinglePlayerPane(keyBinds);
        Pane initialPane = new Pane();
        scene = new Scene(initialPane, 640, 480);
        scene.getStylesheets().add(
                getClass().getResource("/styles/theme.css").toExternalForm()
        );
        menuPane.setOnConfig(this::showConfig);
        menuPane.setOnSinglePlayer(this::showSinglePlayer);
        singlePlayerPane.setOnReturnMenu(this::showMenu);
        configPane = new ConfigPane(keyBinds);
        configPane.setOnReturnMenu(this::showMenu);
    }

    public void execute(Stage stage) {
        stage.setScene(scene);
        stage.setFullScreen(true);
        stage.show();
    }

    public void showGame() {
        showContent(gamePane);
    }

    public void showMenu() {
        showContent(menuPane);
    }

    public void showSinglePlayer() {
        showContent(singlePlayerPane);
    }

    public void showConfig() {
        showContent(configPane);
    }

    public Scene getScene() {
        return scene;
    }

    public BoardPane getBoardPane() {
        return gamePane.getBoardPane();
    }

    public ScorePane getScorePane() {
        return gamePane.getScorePane();
    }

    public SpinClearPane getSpinClearPane() {
        return gamePane.getSpinClearPane();
    }

    public HoldPane getHoldPane() {
        return gamePane.getHoldPane();
    }

    public NextQueuePane getNextQueuePane() {
        return gamePane.getNextQueuePane();
    }

    private void showContent(Parent content) {
        scene.setRoot(content);
    }

    public void setOnSprint(Runnable action) {
        singlePlayerPane.setOnSprint(action);
    }

    public void setOnCheeseSprint(Runnable action) {
        singlePlayerPane.setOnCheeseSprint(action);
    }

    public void setOnZen(Runnable action) {
        singlePlayerPane.setOnZen(action);
    }

    public void setOnExit(Runnable action) {
        menuPane.setOnExit(action);
    }

    public void setOnRestart(Runnable action) {
        gamePane.setOnRestart(action);
    }

    public void setOnReplay(Runnable action) {
        gamePane.setOnReplay(action);
    }

    public void setOnReturn(Runnable action) {
        gamePane.setOnReturn(action);
    }

    public void onGameOver() {
        gamePane.showGameOver("GAME OVER!");
    }

    public void onReplayFinished() {
        gamePane.showGameOver("Replay Finished");
    }

    public void onStart() {
        gamePane.hideGameOver();
    }
}
