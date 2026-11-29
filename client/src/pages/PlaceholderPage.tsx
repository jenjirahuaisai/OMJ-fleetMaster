interface Props {
    title: string;
    owner: string;
}

// Temporary page until the owner builds the real screen.
export default function PlaceholderPage({ title, owner }: Props) {
    return (
        <section>
            <h1>{title}</h1>
            <p>Coming soon, built by {owner}.</p>
        </section>
    );
}