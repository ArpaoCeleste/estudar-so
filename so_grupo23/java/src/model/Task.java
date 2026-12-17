package model;

public class Task {

    private final int  id;

    private final int  value;

    public Task(int id, int value){

      this.id = id;
      this.value = value;

    }

    public int getId() {
        return id;
    }

    public int getValue() {
        return value;
    }

   public long process() {
    return (long) value * value;
    }

}
