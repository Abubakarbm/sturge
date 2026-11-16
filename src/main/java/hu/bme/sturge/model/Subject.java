package hu.bme.sturge.model;

/**
 * A university course. Its topics are held by {@link StudyLibrary} in a
 * {@code Map<Subject, List<Topic>>}, which is safe because a subject's hash
 * depends only on its immutable id.
 */
public class Subject extends StudyItem {

    private static final long serialVersionUID = 1L;

    /** Short code shown next to the name, for example "BMEVIAUA00". Optional. */
    private String code = "";

    public Subject(String name) {
        super(name);
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code == null ? "" : code.strip();
    }
}
