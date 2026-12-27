import { useState } from "react";
import { ArrowDown, Banknote, CreditCard, Smartphone } from "lucide-react";
import { Link } from "react-router";
import Corridor from "../Corridor";
import Carousel from "../home/Carousel";
import ChatBot from "../home/ChatBot";
import { Appointment, Payment, Pharmacy, Report } from "../home/Scenes";
import ThemePicker from "../ThemePicker";
import { Logo } from "../ui";

const directions = [
  { to: "#appointments", label: "Appointments" },
  { to: "#reports", label: "Reports explained" },
  { to: "#pharmacy", label: "Pharmacy" },
  { to: "#payments", label: "Payments" },
];

// After the first one, the pictures follow the order of the sign above them.
const slides = [
  { name: "the waiting area", picture: <Corridor /> },
  { name: "appointments", picture: <Appointment /> },
  { name: "reports explained", picture: <Report /> },
  { name: "the pharmacy", picture: <Pharmacy /> },
  { name: "payments", picture: <Payment /> },
];

const steps = [
  { title: "Ask for a time", text: "Choose a doctor, a date and a time, and say why you are coming." },
  { title: "The doctor replies", text: "They confirm or decline, and you get an email either way." },
  { title: "Come in", text: "Your visit is in your appointments. If plans change, cancel it there." },
  { title: "Read it again at home", text: "The doctor's notes and your prescription stay in your account." },
];

// Made-up values that show what an explained report looks like.
const readings = [
  { name: "Haemoglobin", meaning: "Carries oxygen in the blood", value: "10.8 g/dL", range: "12.0 to 15.5", flag: "LOW", label: "Low" },
  { name: "White cell count", meaning: "Helps fight infection", value: "7,200 /µL", range: "4,000 to 11,000", flag: "NORMAL", label: "Normal" },
  { name: "Platelets", meaning: "Help blood to clot", value: "2.6 lakh /µL", range: "1.5 to 4.5 lakh", flag: "NORMAL", label: "Normal" },
];

const payments = [
  { icon: Smartphone, title: "UPI", text: "Pay online from your bill" },
  { icon: CreditCard, title: "Card", text: "Pay online from your bill" },
  { icon: Banknote, title: "Cash", text: "Pay at the front desk" },
];

const questions = [
  "What are the visiting hours?",
  "What should I bring when I am admitted?",
  "How do I prepare for a fasting blood test?",
];

export default function Landing() {
  const [slide, setSlide] = useState(0);
  return (
    <div className="landing">
      <header className="landing-bar">
        <p className="brand">
          <Logo /> Smart Healthcare
        </p>
        <div className="landing-tools">
          <ThemePicker />
          <Link className="button primary" to="/login">
            Sign in
          </Link>
        </div>
      </header>

      <main>
        <section className="arrival">
          <div className="arrival-text">
            <h1>
              Your hospital visit, <span>from booking to bill</span>
            </h1>
            <p>
              Book a doctor, have your reports explained, and see your prescriptions and payments in
              one account.
            </p>
            <div className="actions">
              <Link className="button primary" to="/register">
                Create a patient account
              </Link>
            </div>
            <p className="emergency">
              In an emergency, call <a href="tel:112">112</a>.
            </p>
          </div>
          <div className="arrival-scene">
            <nav className="hanging-sign" aria-label="On this page">
              {directions.map(({ to, label }, i) => (
                <a key={to} href={to} data-shown={slide === i + 1 || undefined}>
                  <ArrowDown aria-hidden /> {label}
                </a>
              ))}
            </nav>
            <Carousel slides={slides} onChange={setSlide} />
          </div>
        </section>

        <section className="route" id="appointments">
          <h2>How a visit goes</h2>
          <ol>
            {steps.map(({ title, text }) => (
              <li key={title}>
                <h3>{title}</h3>
                <p>{text}</p>
              </li>
            ))}
          </ol>
        </section>

        <section className="stop" id="reports">
          <div className="stop-text">
            <h2>Understand your report</h2>
            <p>
              Attach a lab report or prescription, as a PDF or a photo. The AI assistant explains each
              result in plain English or Hindi and suggests questions for your doctor.
            </p>
            <p className="hint">
              AI can misread documents. Check the values against the original, and ask your doctor
              before you change any medicine.
            </p>
          </div>
          <figure>
            <ul className="readings">
              {readings.map((r) => (
                <li key={r.name}>
                  <div>
                    <strong>{r.name}</strong>
                    <p>{r.meaning}</p>
                  </div>
                  <div className="reading-value">
                    <strong>{r.value}</strong>
                    <p>Range {r.range}</p>
                  </div>
                  <span className="status" data-flag={r.flag}>
                    {r.label}
                  </span>
                </li>
              ))}
            </ul>
            <figcaption className="hint">Example report</figcaption>
          </figure>
        </section>

        <section className="stop counter" id="pharmacy">
          <div className="stop-text">
            <h2>Know the price before you reach the counter</h2>
            <p>
              See what your prescription costs at the hospital pharmacy. When another brand of the same
              medicine costs less, you see that too.
            </p>
          </div>
          <figure>
            <dl className="price-tags">
              <div>
                <dt>Brand A, paracetamol 650 mg</dt>
                <dd>₹34</dd>
              </div>
              <div className="lower">
                <dt>Brand B, same medicine for less</dt>
                <dd>₹21</dd>
              </div>
            </dl>
            <figcaption className="hint">Example prices for a strip of 15 tablets</figcaption>
          </figure>
        </section>

        <section className="stop pay" id="payments">
          <div className="stop-text">
            <h2>Pay your way</h2>
            <p>Bills for visits and medicines are listed together, and each payment has a receipt.</p>
          </div>
          <ul>
            {payments.map(({ icon: Icon, title, text }) => (
              <li key={title}>
                <Icon aria-hidden />
                <h3>{title}</h3>
                <p>{text}</p>
              </li>
            ))}
          </ul>
        </section>

        <section className="help-desk">
          <div>
            <h2>Questions? Ask the hospital guide</h2>
            <p>Ask in the chat on this page. It answers from the hospital's own documents and names the page.</p>
            <div className="actions">
              <Link className="button primary" to="/register">
                Create a patient account
              </Link>
              <Link className="button" to="/login">
                Sign in
              </Link>
            </div>
          </div>
          <ul>
            {questions.map((question) => (
              <li key={question}>{question}</li>
            ))}
          </ul>
        </section>
      </main>

      <footer className="landing-foot">
        <p className="brand">
          <Logo /> © {new Date().getFullYear()} Smart Healthcare
        </p>
        <p>
          Doctors and front desk staff: <Link to="/login">sign in</Link>
        </p>
        <p>
          Emergency: <a href="tel:112">112</a>
        </p>
      </footer>
      <ChatBot />
    </div>
  );
}
