package model;

import model.enums.LetterGrade;

import java.io.Serializable;

public class Grade implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final double PASS_MARK = 60.0;

    private final int score;

    public Grade(int score) {
        if (score < 0 || score > 100) {
            throw new IllegalArgumentException("Score must be between 0 and 100");
        }
        this.score = score;
    }

    public int getScore() {
        return score;
    }


// LetterGrade.fromScore(score) -> score to (A,B+,B,C+,C,D+,D,F)
    public String getLetterGrade() {
        return LetterGrade.fromScore(score).display();
    }

    public double getGradePoints() {
        return LetterGrade.fromScore(score).getPoints();
    }

    public boolean isPassed() {
        return score >= PASS_MARK;
    }   // score >= 60

    @Override
    public String toString() {
        return score + " (" + getLetterGrade() + ")";
    }
}
