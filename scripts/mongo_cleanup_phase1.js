// MongoDB Cleanup Script - Phase 1.2
// Purpose: Delete api_keys collection from the database

// Connect to the database
db = db.getSiblingDB('log_analysis_v2');

print("=== Phase 1.2: Database Cleanup ===");
print("");

// Check if api_keys collection exists
var collections = db.getCollectionNames();
print("Current collections in database:");
collections.forEach(function(collection) {
    print("  - " + collection);
});
print("");

// Check if api_keys collection exists
if (collections.indexOf('api_keys') !== -1) {
    print("Found 'api_keys' collection. Checking document count...");
    var count = db.api_keys.count();
    print("  Documents in api_keys: " + count);
    print("");
    
    // Drop the collection
    print("Dropping 'api_keys' collection...");
    db.api_keys.drop();
    print("✓ Successfully dropped 'api_keys' collection");
} else {
    print("✓ 'api_keys' collection does not exist (already clean)");
}

print("");
print("=== Verification ===");
collections = db.getCollectionNames();
print("Remaining collections:");
collections.forEach(function(collection) {
    print("  - " + collection);
});

print("");
print("=== Cleanup Complete ===");
