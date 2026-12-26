package com.krikbuzz.simulator;

import java.util.List;

/** Fictional squads for the demo match. The last five players bowl. */
public record Team(String name, List<String> players) {

    public static final Team NAGPUR = new Team("Nagpur Strikers", List.of("Aarav Deshmukh", "Vihaan Kale",
            "Ishaan Rao", "Kabir Joshi", "Reyansh Patil", "Arjun Mehta", "Dev Bhosale", "Yash Wankhede",
            "Om Thakre", "Neel Gadkari", "Rudra Shinde"));

    public static final Team NASHIK = new Team("Nashik Warriors", List.of("Atharv Pagar", "Sai Borse",
            "Tanish Aher", "Parth Sonawane", "Mihir Jadhav", "Soham Nikam", "Ved Khairnar", "Ansh Gaikwad",
            "Harsh Mali", "Raj Shewale", "Kunal Wagh"));

    public String bowlerForOver(int zeroBasedOver) {
        return players.get(players.size() - 1 - (zeroBasedOver % 5));
    }
}
