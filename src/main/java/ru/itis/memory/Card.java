package ru.itis.memory;

public class Card {
    private final int index;
    private int imageId = -1;
    private boolean faceUp = false;
    private boolean matched = false;
    private double scaleX = 1.0; // От 1.0 до 0.0 и обратно для 3D-анимации переворота

    public Card(int index) {
        this.index = index;
    }

    public int getIndex() { return index; }
    public int getImageId() { return imageId; }
    public void setImageId(int imageId) { this.imageId = imageId; }
    public boolean isFaceUp() { return faceUp; }
    public void setFaceUp(boolean faceUp) { this.faceUp = faceUp; }
    public boolean isMatched() { return matched; }
    public void setMatched(boolean matched) { this.matched = matched; }
    public double getScaleX() { return scaleX; }
    public void setScaleX(double scaleX) { this.scaleX = scaleX; }
}
