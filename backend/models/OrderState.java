package backend.models;

public enum OrderState {
    RECEIVED("Order Received", 0),
    PREPARING("Being Prepared", 25),
    OUT_FOR_DELIVERY("Out for Delivery", 60),
    DELIVERED("Delivered", 100),
    CANCELLED("Cancelled", -1);
    
    private final String displayName;
    private final int progressPercentage;
    
    OrderState(String displayName, int progressPercentage) {
        this.displayName = displayName;
        this.progressPercentage = progressPercentage;
    }
    
    public String getDisplayName() { return displayName; }
    public int getProgressPercentage() { return progressPercentage; }
    
    public OrderState nextState() {
        switch (this) {
            case RECEIVED: return PREPARING;
            case PREPARING: return OUT_FOR_DELIVERY;
            case OUT_FOR_DELIVERY: return DELIVERED;
            default: return this;
        }
    }
    
    public boolean isFinal() {
        return this == DELIVERED || this == CANCELLED;
    }
}