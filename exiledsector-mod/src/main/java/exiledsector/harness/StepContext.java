package exiledsector.harness;

record StepContext(int frame, float seconds, HarnessLog log, int firstLogLine, int caseFirstLogLine, ScreenCapture capture, HarnessResults results) {

    boolean firstFrame() {
        return frame == 0;
    }
}
