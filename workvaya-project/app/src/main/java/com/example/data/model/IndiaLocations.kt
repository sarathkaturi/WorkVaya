package com.example.data.model

/**
 * Complete list of India's 28 States and 8 Union Territories with representative districts/cities.
 */
object IndiaLocations {
  val statesAndUTs: Map<String, List<String>> = linkedMapOf(
    "Andhra Pradesh" to listOf("Visakhapatnam", "Vijayawada", "Guntur", "Tirupati", "Kurnool", "Nellore"),
    "Arunachal Pradesh" to listOf("Itanagar", "Tawang", "Naharlagun", "Pasighat"),
    "Assam" to listOf("Guwahati", "Silchar", "Dibrugarh", "Jorhat", "Tezpur"),
    "Bihar" to listOf("Patna", "Gaya", "Bhagalpur", "Muzaffarpur", "Darbhanga"),
    "Chhattisgarh" to listOf("Raipur", "Bilaspur", "Durg", "Korba", "Jagdalpur"),
    "Goa" to listOf("Panaji", "Margao", "Vasco da Gama", "Mapusa"),
    "Gujarat" to listOf("Ahmedabad", "Surat", "Vadodara", "Rajkot", "Gandhinagar"),
    "Haryana" to listOf("Gurugram", "Faridabad", "Panipat", "Ambala", "Hisar"),
    "Himachal Pradesh" to listOf("Shimla", "Dharamshala", "Manali", "Solan", "Mandi"),
    "Jharkhand" to listOf("Ranchi", "Jamshedpur", "Dhanbad", "Bokaro", "Hazaribagh"),
    "Karnataka" to listOf("Bengaluru Urban", "Mysuru", "Mangaluru", "Hubballi", "Belagavi"),
    "Kerala" to listOf("Thiruvananthapuram", "Kochi", "Kozhikode", "Thrissur", "Kollam"),
    "Madhya Pradesh" to listOf("Bhopal", "Indore", "Gwalior", "Jabalpur", "Ujjain"),
    "Maharashtra" to listOf("Mumbai Suburban", "Pune", "Nagpur", "Nashik", "Thane", "Aurangabad"),
    "Manipur" to listOf("Imphal East", "Imphal West", "Thoubal", "Churachandpur"),
    "Meghalaya" to listOf("Shillong", "Tura", "Jowai", "Nongstoin"),
    "Mizoram" to listOf("Aizawl", "Lunglei", "Champhai", "Kolasib"),
    "Nagaland" to listOf("Kohima", "Dimapur", "Mokokchung", "Tuensang"),
    "Odisha" to listOf("Bhubaneswar", "Cuttack", "Rourkela", "Puri", "Sambalpur"),
    "Punjab" to listOf("Ludhiana", "Amritsar", "Jalandhar", "Patiala", "Mohali"),
    "Rajasthan" to listOf("Jaipur", "Jodhpur", "Udaipur", "Kota", "Ajmer"),
    "Sikkim" to listOf("Gangtok", "Namchi", "Gyalshing", "Mangan"),
    "Tamil Nadu" to listOf("Chennai", "Coimbatore", "Madurai", "Tiruchirappalli", "Salem"),
    "Telangana" to listOf("Hyderabad", "Warangal", "Nizamabad", "Karimnagar", "Khammam"),
    "Tripura" to listOf("Agartala", "Udaipur", "Dharmanagar", "Kailashahar"),
    "Uttar Pradesh" to listOf("Lucknow", "Noida", "Kanpur", "Varanasi", "Agra", "Prayagraj"),
    "Uttarakhand" to listOf("Dehradun", "Haridwar", "Nainital", "Haldwani", "Rishikesh"),
    "West Bengal" to listOf("Kolkata", "Howrah", "Siliguri", "Durgapur", "Asansol"),
    // 8 Union Territories
    "Andaman and Nicobar Islands (UT)" to listOf("Port Blair", "Nicobar", "North and Middle Andaman"),
    "Chandigarh (UT)" to listOf("Chandigarh"),
    "Dadra and Nagar Haveli and Daman and Diu (UT)" to listOf("Daman", "Diu", "Silvassa"),
    "Delhi (NCT)" to listOf("New Delhi", "Central Delhi", "South Delhi", "North Delhi", "East Delhi"),
    "Jammu and Kashmir (UT)" to listOf("Srinagar", "Jammu", "Anantnag", "Baramulla"),
    "Ladakh (UT)" to listOf("Leh", "Kargil"),
    "Lakshadweep (UT)" to listOf("Kavaratti", "Agatti", "Minicoy"),
    "Puducherry (UT)" to listOf("Puducherry", "Karaikal", "Mahe", "Yanam")
  )

  val allStates: List<String> = statesAndUTs.keys.toList()

  fun districtsFor(state: String): List<String> = statesAndUTs[state] ?: listOf("Central")
}
