package app.hudlessons;

/** One lesson file in the list: in Google Drive (id = Drive file id), in a folder on the phone or USB stick (id = document address), or a copy kept on the phone. */
final class Item {
    static final int DRIVE = 0, FOLDER = 1, SAVED = 2;
    final String name;
    final String id;
    final int source;
    final long time;

    Item(String name, String id, int source, long time) {
        this.name = name;
        this.id = id;
        this.source = source;
        this.time = time;
    }
}
