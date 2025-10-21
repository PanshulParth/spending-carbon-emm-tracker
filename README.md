# 🌱 Carbon Spending Tracker

A **Java Swing + SQLite desktop application** that helps users **track personal spending** while estimating their **carbon emissions**.  
Each expense you record is analyzed for its CO₂ impact based on category-specific emission factors and live currency conversion.

---

## 🚀 Features

- 💸 **Track daily expenses** by category, amount, date, and currency  
- 🌍 **Estimate CO₂ emissions** automatically (kg CO₂e)  
- 📊 **Interactive Carbon Dashboard**
  - Category-wise emission bars  
  - Eco Score indicator  
  - Average daily & total monthly emissions  
- 🧾 **Add, edit, and delete** expense entries  
- 🪙 **Multi-currency support** (INR, USD, EUR, GBP with conversion)  
- 🧩 **Custom categories** with personalized emission factors  
- 🔎 **Advanced filters** — filter by date range, category, and currency  
- 💬 **Eco feedback** messages (e.g., “You’re below average CO₂ this month!”)

---

## 🧠 Tech Stack

| Component | Technology |
|------------|-------------|
| **Language** | Java (OpenJDK 17+) |
| **Database** | SQLite (via JDBC) |
| **UI Framework** | Java Swing |
| **Libraries** | `sqlite-jdbc`, `jcalendar` |
| **Build Tool** | Manual CLI (`javac`, `java`) |

---

## ⚙️ Setup & Run

### 1️⃣ Clone the Repository
```bash
git clone https://github.com/anshagarwxl/carbon-spending-tracker.git
cd carbon-spending-tracker
```


---

## 💡 How It Works

Add a spending entry via the form.  
The app converts the amount to INR (if required).  
It computes CO₂ emissions using the selected category’s factor.  
The dashboard updates totals, averages, and eco-score instantly.

---

## 🎨 UI Overview

- **Left Panel**: Entry form, filters, and transaction table  
- **Right Panel**: Carbon Dashboard showing emissions summary and eco-score  
- **Bottom Bar**: Live totals — Total Spending & Total Emissions  

---

## 🧹 Future Enhancements

- 🔔 Emission alerts for high-impact categories  
- 📈 Monthly emission & spending trends  
- ☁️ Cloud sync for multi-device access  
- 🧮 Dynamic factor updates via open climate APIs  

---

## 👨‍💻 Author

Ansh Agarwal  
📍 [GitHub @anshagarwxl](https://github.com/anshagarwxl) 

---

## 📜 License

This project is licensed under the MIT License.  
Feel free to use, modify, and distribute responsibly.

---
